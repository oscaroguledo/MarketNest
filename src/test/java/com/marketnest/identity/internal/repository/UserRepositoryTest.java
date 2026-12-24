package com.marketnest.identity.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.marketnest.identity.internal.entity.Permission;
import com.marketnest.identity.internal.entity.Role;
import com.marketnest.identity.internal.entity.RolePermission;
import com.marketnest.identity.internal.entity.User;
import com.marketnest.identity.internal.entity.User.UserType;
import com.marketnest.identity.internal.entity.UserAddress;
import com.marketnest.identity.internal.entity.UserAddress.AddressType;
import com.marketnest.shared.persistence.JpaAuditingConfig;
import com.marketnest.shared.persistence.PostgresContainerConfig;
import java.util.UUID;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({PostgresContainerConfig.class, JpaAuditingConfig.class})
class UserRepositoryTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private TestEntityManager em;

    private User customer(String email) {
        return new User("Ada", "Obi", email, "hash", UserType.CUSTOMER);
    }

    private User save(User user) {
        User saved = users.saveAndFlush(user);
        em.clear();
        return saved;
    }

    @Test
    void findByEmailIgnoresCaseAndSpaces() {
        save(customer("ada@example.com"));

        assertThat(users.findByEmail(" ADA@Example.com ")).isPresent();
        assertThat(users.findByEmail("someone@example.com")).isEmpty();
    }

    @Test
    void existsByEmail() {
        save(customer("ada@example.com"));

        assertThat(users.existsByEmail("Ada@Example.com")).isTrue();
        assertThat(users.existsByEmail("someone@example.com")).isFalse();
    }

    @Test
    void rejectsSameEmailWithDifferentCase() {
        save(customer("ada@example.com"));

        assertThatThrownBy(() -> users.saveAndFlush(customer("ADA@example.com")))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findWithPermissionsByEmailLoadsRoleAndPermissions() {
        Permission approve = em.persist(new Permission("report:export", null));
        Role role = new Role("MERCHANDISER", null);
        role.addPermission(approve);
        em.persist(role);

        User staff = new User("Chidi", "Eze", "chidi@example.com", "hash", UserType.STAFF);
        staff.setRole(role);
        save(staff);

        User found = users.findWithPermissionsByEmail("Chidi@Example.com").orElseThrow();
        em.clear();

        assertThat(Hibernate.isInitialized(found.getRole())).isTrue();
        assertThat(found.getRole().getRolePermissions())
            .extracting(RolePermission::getPermission)
            .extracting(Permission::getCode)
            .containsExactly("report:export");
    }

    @Test
    void findWithPermissionsByEmailWorksForUsersWithoutRole() {
        save(customer("ada@example.com"));

        User found = users.findWithPermissionsByEmail("ada@example.com").orElseThrow();

        assertThat(found.getRole()).isNull();
    }

    @Test
    void findWithPermissionsByIdLoadsRoleAndPermissions() {
        Permission export = em.persist(new Permission("report:export", null));
        Role role = new Role("MERCHANDISER", null);
        role.addPermission(export);
        em.persist(role);

        User staff = new User("Chidi", "Eze", "chidi@example.com", "hash", UserType.STAFF);
        staff.setRole(role);
        UUID id = save(staff).getId();

        User found = users.findWithPermissionsById(id).orElseThrow();
        em.clear();

        assertThat(Hibernate.isInitialized(found.getRole())).isTrue();
        assertThat(found.getRole().getRolePermissions())
            .extracting(RolePermission::getPermission)
            .extracting(Permission::getCode)
            .containsExactly("report:export");
    }

    @Test
    void findWithAddressesByIdLoadsAddresses() {
        User user = customer("ada@example.com");
        user.addAddress(new UserAddress(AddressType.BOTH, "1 Allen Avenue", "Lagos", "NG"));
        user.addAddress(new UserAddress(AddressType.DELIVERY, "2 Awolowo Road", "Lagos", "NG"));
        User saved = save(user);

        User found = users.findWithAddressesById(saved.getId()).orElseThrow();
        em.clear();

        assertThat(Hibernate.isInitialized(found.getAddresses())).isTrue();
        assertThat(found.getAddresses()).hasSize(2);
        assertThat(found.getDefaultAddress())
            .get()
            .extracting(UserAddress::getAddressLine1)
            .isEqualTo("1 Allen Avenue");
    }

    @Test
    void fillsInAuditColumns() {
        User saved = save(customer("ada@example.com"));

        User found = users.findById(saved.getId()).orElseThrow();

        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
        // nobody is logged in during the test
        assertThat(found.getCreatedBy()).isNull();
    }
}

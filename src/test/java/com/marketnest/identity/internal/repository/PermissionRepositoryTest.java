package com.marketnest.identity.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.marketnest.identity.internal.entity.Permission;
import com.marketnest.identity.internal.entity.Role;
import com.marketnest.shared.persistence.JpaAuditingConfig;
import com.marketnest.shared.persistence.PostgresContainerConfig;
import java.util.List;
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
class PermissionRepositoryTest {

    @Autowired
    private PermissionRepository permissions;

    @Autowired
    private TestEntityManager em;

    private Permission save(String code) {
        Permission saved = permissions.saveAndFlush(new Permission(code, null));
        em.clear();
        return saved;
    }

    @Test
    void findByCode() {
        save("product:approve");

        assertThat(permissions.findByCode("product:approve")).isPresent();
        assertThat(permissions.findByCode("product:delete")).isEmpty();
    }

    @Test
    void existsByCode() {
        save("product:approve");

        assertThat(permissions.existsByCode("product:approve")).isTrue();
        assertThat(permissions.existsByCode("product:delete")).isFalse();
    }

    @Test
    void rejectsDuplicateCode() {
        save("product:approve");

        assertThatThrownBy(() -> permissions.saveAndFlush(new Permission("product:approve", null)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findAllByCodeInReturnsTheMatches() {
        save("product:approve");
        save("product:delete");
        save("user:suspend");

        assertThat(permissions.findAllByCodeIn(List.of("product:approve", "user:suspend")))
            .extracting(Permission::getCode)
            .containsExactlyInAnyOrder("product:approve", "user:suspend");
    }

    @Test
    void findAllByCodeInLeavesOutUnknownCodes() {
        save("product:approve");

        assertThat(permissions.findAllByCodeIn(List.of("product:approve", "typo:here")))
            .extracting(Permission::getCode)
            .containsExactly("product:approve");
    }

    @Test
    void findAllByCodeInWithNoCodes() {
        save("product:approve");

        assertThat(permissions.findAllByCodeIn(List.of())).isEmpty();
    }

    @Test
    void cannotDeleteAPermissionARoleStillHas() {
        Permission approve = em.persist(new Permission("product:approve", null));
        Role role = new Role("ADMIN", null);
        role.addPermission(approve);
        em.persistAndFlush(role);
        em.clear();

        assertThatThrownBy(() -> {
            permissions.deleteById(approve.getId());
            permissions.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }
}

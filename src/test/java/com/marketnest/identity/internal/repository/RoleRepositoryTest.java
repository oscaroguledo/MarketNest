package com.marketnest.identity.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.marketnest.identity.internal.entity.Permission;
import com.marketnest.identity.internal.entity.Role;
import com.marketnest.identity.internal.entity.RolePermission;
import com.marketnest.shared.persistence.JpaAuditingConfig;
import com.marketnest.shared.persistence.PostgresContainerConfig;
import jakarta.persistence.PersistenceException;
import java.util.List;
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
class RoleRepositoryTest {

    @Autowired
    private RoleRepository roles;

    @Autowired
    private TestEntityManager em;

    private Permission permission(String code) {
        return em.persist(new Permission(code, null));
    }

    private Role save(Role role) {
        Role saved = roles.saveAndFlush(role);
        em.clear();
        return saved;
    }

    @Test
    void defaultRolesAreSeeded() {
        assertThat(codes("ADMIN")).containsExactlyInAnyOrder(
            "user:read", "user:manage", "staff:manage", "role:manage", "product:manage",
            "product:approve", "order:read", "order:manage", "review:moderate");
        assertThat(codes("SUPPORT"))
            .containsExactlyInAnyOrder("user:read", "user:manage", "order:read", "order:manage");
        assertThat(codes("CATALOG_MANAGER"))
            .containsExactlyInAnyOrder("product:manage", "product:approve", "review:moderate");
    }

    private List<String> codes(String roleName) {
        return roles.findWithPermissionsByName(roleName).orElseThrow().getRolePermissions().stream()
            .map(rp -> rp.getPermission().getCode())
            .toList();
    }

    @Test
    void findByName() {
        save(new Role("EDITOR", "Full access"));

        assertThat(roles.findByName("EDITOR"))
            .get()
            .extracting(Role::getDescription)
            .isEqualTo("Full access");
        assertThat(roles.findByName("AUDITOR")).isEmpty();
    }

    @Test
    void existsByName() {
        save(new Role("EDITOR", null));

        assertThat(roles.existsByName("EDITOR")).isTrue();
        assertThat(roles.existsByName("AUDITOR")).isFalse();
    }

    @Test
    void rejectsDuplicateName() {
        save(new Role("EDITOR", null));

        assertThatThrownBy(() -> roles.saveAndFlush(new Role("EDITOR", null)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findWithPermissionsByIdLoadsPermissions() {
        Role role = new Role("MERCHANDISER", null);
        role.addPermission(permission("report:export"));
        role.addPermission(permission("report:delete"));
        UUID id = save(role).getId();

        Role found = roles.findWithPermissionsById(id).orElseThrow();
        em.clear();

        assertThat(Hibernate.isInitialized(found.getRolePermissions())).isTrue();
        assertThat(found.getRolePermissions())
            .extracting(RolePermission::getPermission)
            .extracting(Permission::getCode)
            .containsExactlyInAnyOrder("report:export", "report:delete");
    }

    @Test
    void findWithPermissionsByNameLoadsPermissions() {
        Role role = new Role("AUDITOR", null);
        role.addPermission(permission("user:suspend"));
        save(role);

        Role found = roles.findWithPermissionsByName("AUDITOR").orElseThrow();
        em.clear();

        assertThat(found.getRolePermissions())
            .extracting(RolePermission::getPermission)
            .extracting(Permission::getCode)
            .containsExactly("user:suspend");
    }

    @Test
    void roleWithoutPermissionsLoadsEmpty() {
        UUID id = save(new Role("VIEWER", null)).getId();

        assertThat(roles.findWithPermissionsById(id))
            .get()
            .extracting(Role::getRolePermissions)
            .satisfies(rps -> assertThat(rps).isEmpty());
    }

    @Test
    void savingTheRoleSavesItsPermissionLinks() {
        Role role = new Role("EDITOR", null);
        role.addPermission(permission("report:export"));
        UUID id = save(role).getId();

        Long links = em.getEntityManager()
            .createQuery("select count(rp) from RolePermission rp where rp.role.id = :id", Long.class)
            .setParameter("id", id)
            .getSingleResult();
        assertThat(links).isEqualTo(1);
    }

    @Test
    void removePermissionDeletesTheLink() {
        Permission approve = permission("report:export");
        Permission delete = permission("report:delete");
        Role role = new Role("EDITOR", null);
        role.addPermission(approve);
        role.addPermission(delete);
        UUID id = save(role).getId();

        Role found = roles.findWithPermissionsById(id).orElseThrow();
        found.removePermission(em.find(Permission.class, delete.getId()));
        save(found);

        assertThat(roles.findWithPermissionsById(id).orElseThrow().getRolePermissions())
            .extracting(RolePermission::getPermission)
            .extracting(Permission::getCode)
            .containsExactly("report:export");
    }

    @Test
    void deletingTheRoleDeletesItsLinksButNotThePermissions() {
        Role role = new Role("EDITOR", null);
        role.addPermission(permission("report:export"));
        UUID id = save(role).getId();

        roles.delete(roles.findWithPermissionsById(id).orElseThrow());
        roles.flush();
        em.clear();

        Long links = em.getEntityManager()
            .createQuery("select count(rp) from RolePermission rp where rp.role.id = :id", Long.class)
            .setParameter("id", id)
            .getSingleResult();
        assertThat(roles.findById(id)).isEmpty();
        assertThat(links).isZero();
        assertThat(em.getEntityManager()
            .createQuery("select p from Permission p where p.code = 'report:export'", Permission.class)
            .getResultList()).hasSize(1);
    }

    @Test
    void removePermissionWorksWithAPermissionLoadedSeparately() {
        Permission approve = permission("report:export");
        Role role = new Role("EDITOR", null);
        role.addPermission(approve);
        UUID id = save(role).getId();

        // loaded and detached, so it's a different object than the one in the role
        Permission detached = em.find(Permission.class, approve.getId());
        em.clear();
        Role found = roles.findWithPermissionsById(id).orElseThrow();

        found.removePermission(detached);
        save(found);

        assertThat(roles.findWithPermissionsById(id).orElseThrow().getRolePermissions()).isEmpty();
    }

    @Test
    void addPermissionSkipsAPermissionLoadedSeparately() {
        Permission approve = permission("report:export");
        Role role = new Role("EDITOR", null);
        role.addPermission(approve);
        UUID id = save(role).getId();

        Permission detached = em.find(Permission.class, approve.getId());
        em.clear();
        Role found = roles.findWithPermissionsById(id).orElseThrow();

        found.addPermission(detached);
        save(found);

        assertThat(roles.findWithPermissionsById(id).orElseThrow().getRolePermissions()).hasSize(1);
    }

    @Test
    void databaseRejectsTheSameLinkTwice() {
        Permission approve = permission("report:export");
        Role role = em.persist(new Role("EDITOR", null));
        em.persist(new RolePermission(role, approve));

        assertThatThrownBy(() -> em.persistAndFlush(new RolePermission(role, approve)))
            .isInstanceOf(PersistenceException.class);
    }
}

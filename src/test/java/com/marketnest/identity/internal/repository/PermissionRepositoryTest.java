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
        save("report:export");

        assertThat(permissions.findByCode("report:export")).isPresent();
        assertThat(permissions.findByCode("report:delete")).isEmpty();
    }

    @Test
    void existsByCode() {
        save("report:export");

        assertThat(permissions.existsByCode("report:export")).isTrue();
        assertThat(permissions.existsByCode("report:delete")).isFalse();
    }

    @Test
    void rejectsDuplicateCode() {
        save("report:export");

        assertThatThrownBy(() -> permissions.saveAndFlush(new Permission("report:export", null)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findAllByCodeInReturnsTheMatches() {
        save("report:export");
        save("report:delete");
        save("user:suspend");

        assertThat(permissions.findAllByCodeIn(List.of("report:export", "user:suspend")))
            .extracting(Permission::getCode)
            .containsExactlyInAnyOrder("report:export", "user:suspend");
    }

    @Test
    void findAllByCodeInLeavesOutUnknownCodes() {
        save("report:export");

        assertThat(permissions.findAllByCodeIn(List.of("report:export", "typo:here")))
            .extracting(Permission::getCode)
            .containsExactly("report:export");
    }

    @Test
    void findAllByCodeInWithNoCodes() {
        save("report:export");

        assertThat(permissions.findAllByCodeIn(List.of())).isEmpty();
    }

    @Test
    void cannotDeleteAPermissionARoleStillHas() {
        Permission approve = em.persist(new Permission("report:export", null));
        Role role = new Role("EDITOR", null);
        role.addPermission(approve);
        em.persistAndFlush(role);
        em.clear();

        assertThatThrownBy(() -> {
            permissions.deleteById(approve.getId());
            permissions.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }
}

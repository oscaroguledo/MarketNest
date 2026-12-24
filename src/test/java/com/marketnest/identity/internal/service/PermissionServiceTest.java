package com.marketnest.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.marketnest.identity.internal.entity.Permission;
import com.marketnest.identity.internal.entity.Role;
import com.marketnest.identity.internal.entity.User;
import com.marketnest.identity.internal.entity.User.AccountStatus;
import com.marketnest.identity.internal.entity.User.UserType;
import com.marketnest.identity.internal.repository.PermissionRepository;
import com.marketnest.identity.internal.repository.UserRepository;
import com.marketnest.identity.internal.service.Exceptions.NotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PermissionServiceTest {

    @Mock
    private PermissionRepository permissions;

    @Mock
    private UserRepository users;

    private PermissionService service;

    @BeforeEach
    void setUp() {
        service = new PermissionService(permissions, users);
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private static Role role(String... codes) {
        Role role = withId(new Role("SUPPORT", null));
        for (String code : codes) {
            role.addPermission(withId(new Permission(code, null)));
        }
        return role;
    }

    private User existing(UserType type, AccountStatus status, Role role) {
        User user = withId(new User("Ada", "Obi", "ada@example.com", "hash", type));
        user.setStatus(status);
        user.setRole(role);
        when(users.findWithPermissionsById(user.getId())).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    void getPermissionsSortedByCode() {
        List<Permission> list = List.of(new Permission("order:read", null));
        when(permissions.findAll(Sort.by("code"))).thenReturn(list);

        assertThat(service.getPermissions()).isSameAs(list);
    }

    @Test
    void getByCode() {
        Permission approve = new Permission("product:approve", null);
        when(permissions.findByCode("product:approve")).thenReturn(Optional.of(approve));

        assertThat(service.getByCode("product:approve")).isSameAs(approve);
    }

    @Test
    void getByCodeWithUnknownCode() {
        when(permissions.findByCode("typo:here")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getByCode("typo:here"))
            .isInstanceOf(NotFoundException.class)
            .hasMessage("Permission typo:here not found");
    }

    @Test
    void activeStaffGetTheirRolesPermissions() {
        User staff = existing(UserType.STAFF, AccountStatus.ACTIVE, role("order:read", "user:manage"));

        assertThat(service.getPermissionCodes(staff.getId())).containsExactlyInAnyOrder("order:read", "user:manage");
    }

    @Test
    void permissionCodesCannotBeChanged() {
        User staff = existing(UserType.STAFF, AccountStatus.ACTIVE, role("order:read"));

        assertThatThrownBy(() -> service.getPermissionCodes(staff.getId()).add("role:manage"))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void staffWithoutARoleHaveNoPermissions() {
        User staff = existing(UserType.STAFF, AccountStatus.ACTIVE, null);

        assertThat(service.getPermissionCodes(staff.getId())).isEmpty();
    }

    @Test
    void staffWithAnEmptyRoleHaveNoPermissions() {
        User staff = existing(UserType.STAFF, AccountStatus.ACTIVE, role());

        assertThat(service.getPermissionCodes(staff.getId())).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = "ACTIVE", mode = EnumSource.Mode.EXCLUDE)
    void staffWhoArentActiveHaveNoPermissions(AccountStatus status) {
        User staff = existing(UserType.STAFF, status, role("order:read", "user:manage"));

        assertThat(service.getPermissionCodes(staff.getId())).isEmpty();
        assertThat(service.hasPermission(staff.getId(), "order:read")).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = UserType.class, names = {"CUSTOMER", "VENDOR"})
    void customersAndVendorsHaveNoPermissions(UserType type) {
        User user = existing(type, AccountStatus.ACTIVE, null);

        assertThat(service.getPermissionCodes(user.getId())).isEmpty();
    }

    @Test
    void unknownUsersHaveNoPermissions() {
        UUID id = UUID.randomUUID();
        when(users.findWithPermissionsById(id)).thenReturn(Optional.empty());

        assertThat(service.getPermissionCodes(id)).isEmpty();
        assertThat(service.hasPermission(id, "order:read")).isFalse();
    }

    @Test
    void hasPermission() {
        User staff = existing(UserType.STAFF, AccountStatus.ACTIVE, role("order:read"));

        assertThat(service.hasPermission(staff.getId(), "order:read")).isTrue();
        assertThat(service.hasPermission(staff.getId(), "order:manage")).isFalse();
    }
}

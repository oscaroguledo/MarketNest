package com.marketnest.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marketnest.identity.internal.entity.Permission;
import com.marketnest.identity.internal.entity.Role;
import com.marketnest.identity.internal.entity.RolePermission;
import com.marketnest.identity.internal.repository.PermissionRepository;
import com.marketnest.identity.internal.repository.RoleRepository;
import com.marketnest.identity.internal.repository.UserRepository;
import com.marketnest.identity.internal.service.Exceptions.NotFoundException;
import com.marketnest.identity.internal.service.Exceptions.ProtectedRoleException;
import com.marketnest.identity.internal.service.Exceptions.RoleAlreadyExistsException;
import com.marketnest.identity.internal.service.Exceptions.RoleInUseException;
import com.marketnest.identity.internal.service.Exceptions.UnknownPermissionsException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class RoleServiceTest {

    @Mock
    private RoleRepository roles;

    @Mock
    private PermissionRepository permissions;

    @Mock
    private UserRepository users;

    private RoleService service;

    private final Permission approve = withId(new Permission("product:approve", null));
    private final Permission manage = withId(new Permission("product:manage", null));
    private final Permission moderate = withId(new Permission("review:moderate", null));

    @BeforeEach
    void setUp() {
        service = new RoleService(roles, permissions, users);
    }

    // ids normally come from the database
    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private Role existing(String name, Permission... list) {
        Role role = withId(new Role(name, null));
        for (Permission permission : list) {
            role.addPermission(permission);
        }
        when(roles.findWithPermissionsById(role.getId())).thenReturn(Optional.of(role));
        return role;
    }

    private static List<String> codes(Role role) {
        return role.getRolePermissions().stream().map(RolePermission::getPermission).map(Permission::getCode).toList();
    }

    // Roles

    @Test
    void getRolesSortedByName() {
        List<Role> list = List.of(new Role("ADMIN", null));
        when(roles.findAll(Sort.by("name"))).thenReturn(list);

        assertThat(service.getRoles()).isSameAs(list);
    }

    @Test
    void getById() {
        Role role = existing("SUPPORT");

        assertThat(service.getById(role.getId())).isSameAs(role);
    }

    @Test
    void getByIdWithUnknownRole() {
        UUID id = UUID.randomUUID();
        when(roles.findWithPermissionsById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(id)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void createRoleWithPermissions() {
        when(roles.existsByName("EDITOR")).thenReturn(false);
        when(permissions.findAllByCodeIn(Set.of("product:approve", "product:manage")))
            .thenReturn(List.of(approve, manage));
        when(roles.save(any(Role.class))).thenAnswer(inv -> inv.getArgument(0));

        Role role = service.createRole(" editor ", "Edits products", List.of("product:approve", "product:manage"));

        assertThat(role.getName()).isEqualTo("EDITOR");
        assertThat(role.getDescription()).isEqualTo("Edits products");
        assertThat(codes(role)).containsExactlyInAnyOrder("product:approve", "product:manage");
        verify(roles).save(role);
    }

    @Test
    void createRoleWithoutPermissions() {
        when(roles.save(any(Role.class))).thenAnswer(inv -> inv.getArgument(0));

        Role role = service.createRole("viewer", null, List.of());

        assertThat(role.getRolePermissions()).isEmpty();
        verify(permissions, never()).findAllByCodeIn(any());
    }

    @Test
    void createRoleIgnoresRepeatedCodes() {
        when(permissions.findAllByCodeIn(Set.of("product:approve"))).thenReturn(List.of(approve));
        when(roles.save(any(Role.class))).thenAnswer(inv -> inv.getArgument(0));

        Role role = service.createRole("editor", null, List.of("product:approve", "product:approve"));

        assertThat(codes(role)).containsExactly("product:approve");
    }

    @Test
    void createRoleRefusesATakenName() {
        when(roles.existsByName("SUPPORT")).thenReturn(true);

        assertThatThrownBy(() -> service.createRole("Support", null, List.of()))
            .isInstanceOf(RoleAlreadyExistsException.class)
            .hasMessageContaining("SUPPORT");
        verify(roles, never()).save(any());
    }

    @Test
    void createRoleRefusesUnknownPermissions() {
        when(permissions.findAllByCodeIn(Set.of("product:approve", "typo:one", "typo:two")))
            .thenReturn(List.of(approve));

        assertThatThrownBy(() -> service.createRole("editor", null, List.of("typo:two", "product:approve", "typo:one")))
            .isInstanceOf(UnknownPermissionsException.class)
            .hasMessage("Unknown permissions: typo:one, typo:two");
        verify(roles, never()).save(any());
    }

    @Test
    void updateRole() {
        Role role = existing("EDITOR");
        when(roles.existsByName("PRODUCT_EDITOR")).thenReturn(false);

        service.updateRole(role.getId(), "product editor", "Edits products");

        assertThat(role.getName()).isEqualTo("PRODUCT_EDITOR");
        assertThat(role.getDescription()).isEqualTo("Edits products");
    }

    @Test
    void updateRoleKeepingTheNameOnlyChangesTheDescription() {
        Role role = existing("EDITOR");

        service.updateRole(role.getId(), "Editor", "New description");

        assertThat(role.getName()).isEqualTo("EDITOR");
        assertThat(role.getDescription()).isEqualTo("New description");
        verify(roles, never()).existsByName(any());
    }

    @Test
    void updateRoleRefusesATakenName() {
        Role role = existing("EDITOR");
        when(roles.existsByName("SUPPORT")).thenReturn(true);

        assertThatThrownBy(() -> service.updateRole(role.getId(), "support", null))
            .isInstanceOf(RoleAlreadyExistsException.class);
        assertThat(role.getName()).isEqualTo("EDITOR");
    }

    @Test
    void deleteRole() {
        Role role = existing("EDITOR");
        when(users.existsByRoleId(role.getId())).thenReturn(false);

        service.deleteRole(role.getId());

        verify(roles).delete(role);
    }

    @Test
    void deleteRoleRefusesWhenStaffStillHaveIt() {
        Role role = existing("EDITOR");
        when(users.existsByRoleId(role.getId())).thenReturn(true);

        assertThatThrownBy(() -> service.deleteRole(role.getId()))
            .isInstanceOf(RoleInUseException.class)
            .hasMessageContaining("EDITOR");
        verify(roles, never()).delete(any());
    }

    // Admin

    @Test
    void adminCannotBeRenamed() {
        Role admin = existing("ADMIN");

        assertThatThrownBy(() -> service.updateRole(admin.getId(), "boss", null))
            .isInstanceOf(ProtectedRoleException.class);
        assertThat(admin.getName()).isEqualTo("ADMIN");
    }

    @Test
    void adminCannotBeDeleted() {
        Role admin = existing("ADMIN");

        assertThatThrownBy(() -> service.deleteRole(admin.getId()))
            .isInstanceOf(ProtectedRoleException.class);
        verify(roles, never()).delete(any());
    }

    @Test
    void adminPermissionsCannotBeChanged() {
        Role admin = existing("ADMIN", approve, manage);

        assertThatThrownBy(() -> service.setPermissions(admin.getId(), List.of()))
            .isInstanceOf(ProtectedRoleException.class);
        assertThatThrownBy(() -> service.removePermission(admin.getId(), "product:approve"))
            .isInstanceOf(ProtectedRoleException.class);
        assertThatThrownBy(() -> service.addPermission(admin.getId(), "review:moderate"))
            .isInstanceOf(ProtectedRoleException.class);
        assertThat(codes(admin)).containsExactlyInAnyOrder("product:approve", "product:manage");
    }

    // Permissions

    @Test
    void getPermissionsSortedByCode() {
        List<Permission> list = List.of(approve, manage);
        when(permissions.findAll(Sort.by("code"))).thenReturn(list);

        assertThat(service.getPermissions()).isSameAs(list);
    }

    @Test
    void setPermissionsReplacesThem() {
        Role role = existing("EDITOR", approve, manage);
        when(permissions.findAllByCodeIn(Set.of("product:manage", "review:moderate")))
            .thenReturn(List.of(manage, moderate));

        service.setPermissions(role.getId(), List.of("product:manage", "review:moderate"));

        assertThat(codes(role)).containsExactlyInAnyOrder("product:manage", "review:moderate");
    }

    @Test
    void setPermissionsMatchesByIdNotObject() {
        Role role = existing("EDITOR", approve);
        // same permission loaded again, as a different object
        Permission approveAgain = new Permission("product:approve", null);
        ReflectionTestUtils.setField(approveAgain, "id", approve.getId());
        when(permissions.findAllByCodeIn(Set.of("product:approve"))).thenReturn(List.of(approveAgain));

        service.setPermissions(role.getId(), List.of("product:approve"));

        assertThat(role.getRolePermissions()).hasSize(1);
    }

    @Test
    void setPermissionsToNoneRemovesThemAll() {
        Role role = existing("EDITOR", approve, manage);

        service.setPermissions(role.getId(), List.of());

        assertThat(role.getRolePermissions()).isEmpty();
    }

    @Test
    void setPermissionsRefusesUnknownCodesAndChangesNothing() {
        Role role = existing("EDITOR", approve);
        when(permissions.findAllByCodeIn(Set.of("typo:one"))).thenReturn(List.of());

        assertThatThrownBy(() -> service.setPermissions(role.getId(), List.of("typo:one")))
            .isInstanceOf(UnknownPermissionsException.class);
        assertThat(codes(role)).containsExactly("product:approve");
    }

    @Test
    void addPermission() {
        Role role = existing("EDITOR", approve);
        when(permissions.findAllByCodeIn(Set.of("review:moderate"))).thenReturn(List.of(moderate));

        service.addPermission(role.getId(), "review:moderate");

        assertThat(codes(role)).containsExactlyInAnyOrder("product:approve", "review:moderate");
    }

    @Test
    void addPermissionRefusesAnUnknownCode() {
        Role role = existing("EDITOR");
        when(permissions.findAllByCodeIn(Set.of("typo:one"))).thenReturn(List.of());

        assertThatThrownBy(() -> service.addPermission(role.getId(), "typo:one"))
            .isInstanceOf(UnknownPermissionsException.class);
    }

    @Test
    void removePermission() {
        Role role = existing("EDITOR", approve, manage);
        when(permissions.findAllByCodeIn(Set.of("product:approve"))).thenReturn(List.of(approve));

        service.removePermission(role.getId(), "product:approve");

        assertThat(codes(role)).containsExactly("product:manage");
    }

    // Names

    @Test
    void normalizeName() {
        assertThat(RoleService.normalizeName(" catalog   manager ")).isEqualTo("CATALOG_MANAGER");
        assertThat(RoleService.normalizeName("Support")).isEqualTo("SUPPORT");
    }
}

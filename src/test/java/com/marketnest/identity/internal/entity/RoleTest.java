package com.marketnest.identity.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RoleTest {

    @Test
    void addPermissionLinksItToTheRole() {
        Role role = new Role("ADMIN", null);
        Permission approve = new Permission("product:approve", null);

        role.addPermission(approve);

        assertThat(role.hasPermission(approve)).isTrue();
        assertThat(role.getRolePermissions()).singleElement().satisfies(rp -> {
            assertThat(rp.getRole()).isSameAs(role);
            assertThat(rp.getPermission()).isSameAs(approve);
        });
    }

    @Test
    void addingTheSamePermissionTwiceKeepsOneLink() {
        Role role = new Role("ADMIN", null);
        Permission approve = new Permission("product:approve", null);

        role.addPermission(approve);
        role.addPermission(approve);

        assertThat(role.getRolePermissions()).hasSize(1);
    }

    @Test
    void removePermission() {
        Role role = new Role("ADMIN", null);
        Permission approve = new Permission("product:approve", null);
        Permission delete = new Permission("product:delete", null);
        role.addPermission(approve);
        role.addPermission(delete);

        role.removePermission(approve);

        assertThat(role.hasPermission(approve)).isFalse();
        assertThat(role.hasPermission(delete)).isTrue();
    }

    @Test
    void removingAPermissionTheRoleDoesNotHaveDoesNothing() {
        Role role = new Role("ADMIN", null);
        role.addPermission(new Permission("product:approve", null));

        role.removePermission(new Permission("product:delete", null));

        assertThat(role.getRolePermissions()).hasSize(1);
    }

    @Test
    void unsavedPermissionsWithTheSameCodeAreDifferent() {
        Role role = new Role("ADMIN", null);
        role.addPermission(new Permission("product:approve", null));

        // no id yet, so only the same object counts as the same permission
        assertThat(role.hasPermission(new Permission("product:approve", null))).isFalse();
    }

    @Test
    void permissionListIsReadOnly() {
        Role role = new Role("ADMIN", null);

        assertThatThrownBy(() -> role.getRolePermissions().clear())
            .isInstanceOf(UnsupportedOperationException.class);
    }
}

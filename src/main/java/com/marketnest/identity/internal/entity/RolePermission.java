package com.marketnest.identity.internal.entity;

import com.marketnest.shared.persistence.AuditableEntity;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(
    name = "role_permissions",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_role_permissions_role_permission",
            columnNames = {"role_id", "permission_id"}
        )
    },
    indexes = {
        // The unique constraint above starts with role_id, so it only speeds up lookups by role.
        // This one covers lookups by permission, and deleting a permission.
        @Index(name = "idx_role_permissions_permission_id", columnList = "permission_id")
    }
)
public class RolePermission extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "role_id",
        nullable = false,
        foreignKey = @ForeignKey(name = "fk_role_permissions_role")
    )
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "permission_id",
        nullable = false,
        foreignKey = @ForeignKey(name = "fk_role_permissions_permission")
    )
    private Permission permission;

    /** Required by JPA. */
    protected RolePermission() {
    }

    public RolePermission(Role role, Permission permission) {
        this.role = role;
        this.permission = permission;
    }

    // Getters (a link is immutable: delete it and add a new one instead)

    public UUID getId() {
        return id;
    }

    public Role getRole() {
        return role;
    }

    public Permission getPermission() {
        return permission;
    }
}

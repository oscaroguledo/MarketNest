package com.marketnest.identity.internal.entity;

import com.marketnest.shared.persistence.AuditableEntity;
import jakarta.persistence.*;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(
    name = "roles",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_roles_name", columnNames = "name")
    }
)
public class Role extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // e.g. ADMIN, SUPPORT
    @Column(nullable = false, length = 50)
    private String name;

    @Column(length = 255)
    private String description;

    @OneToMany(mappedBy = "role", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<RolePermission> rolePermissions = new HashSet<>();

    protected Role() {
    }

    public Role(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public void addPermission(Permission permission) {
        if (hasPermission(permission)) {
            return;
        }
        rolePermissions.add(new RolePermission(this, permission));
    }

    public void removePermission(Permission permission) {
        rolePermissions.removeIf(rp -> samePermission(rp.getPermission(), permission));
    }

    public boolean hasPermission(Permission permission) {
        return rolePermissions.stream().anyMatch(rp -> samePermission(rp.getPermission(), permission));
    }

    // by id, so a permission loaded in another transaction still matches
    private static boolean samePermission(Permission a, Permission b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Set<RolePermission> getRolePermissions() {
        return Collections.unmodifiableSet(rolePermissions);
    }
}

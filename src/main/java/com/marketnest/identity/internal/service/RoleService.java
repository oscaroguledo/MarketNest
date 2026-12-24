package com.marketnest.identity.internal.service;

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
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RoleService {

    // the seeder looks it up by name and it must keep every permission
    static final String ADMIN = "ADMIN";

    private final RoleRepository roles;
    private final PermissionRepository permissions;
    private final UserRepository users;

    public RoleService(RoleRepository roles, PermissionRepository permissions, UserRepository users) {
        this.roles = roles;
        this.permissions = permissions;
        this.users = users;
    }

    // Roles

    public List<Role> getRoles() {
        return roles.findAll(Sort.by("name"));
    }

    public Role getById(UUID id) {
        return roles.findWithPermissionsById(id).orElseThrow(() -> new NotFoundException("Role", id));
    }

    @Transactional
    public Role createRole(String name, String description, Collection<String> permissionCodes) {
        String normalized = normalizeName(name);
        if (roles.existsByName(normalized)) {
            throw new RoleAlreadyExistsException(normalized);
        }
        Role role = new Role(normalized, description);
        findPermissions(permissionCodes).forEach(role::addPermission);
        return roles.save(role);
    }

    @Transactional
    public Role updateRole(UUID id, String name, String description) {
        Role role = getEditable(id);
        String normalized = normalizeName(name);
        if (!normalized.equals(role.getName()) && roles.existsByName(normalized)) {
            throw new RoleAlreadyExistsException(normalized);
        }
        role.setName(normalized);
        role.setDescription(description);
        return role;
    }

    @Transactional
    public void deleteRole(UUID id) {
        Role role = getEditable(id);
        if (users.existsByRoleId(id)) {
            throw new RoleInUseException(role.getName());
        }
        roles.delete(role);
    }

    // Permissions

    public List<Permission> getPermissions() {
        return permissions.findAll(Sort.by("code"));
    }

    // replaces the role's permissions with exactly these
    @Transactional
    public Role setPermissions(UUID roleId, Collection<String> permissionCodes) {
        Role role = getEditable(roleId);
        List<Permission> wanted = findPermissions(permissionCodes);
        Set<UUID> wantedIds = wanted.stream().map(Permission::getId).collect(Collectors.toSet());
        List<Permission> current = role.getRolePermissions().stream().map(RolePermission::getPermission).toList();

        current.stream().filter(p -> !wantedIds.contains(p.getId())).forEach(role::removePermission);
        wanted.forEach(role::addPermission);
        return role;
    }

    @Transactional
    public Role addPermission(UUID roleId, String permissionCode) {
        Role role = getEditable(roleId);
        findPermissions(List.of(permissionCode)).forEach(role::addPermission);
        return role;
    }

    @Transactional
    public Role removePermission(UUID roleId, String permissionCode) {
        Role role = getEditable(roleId);
        findPermissions(List.of(permissionCode)).forEach(role::removePermission);
        return role;
    }

    private Role getEditable(UUID id) {
        Role role = getById(id);
        if (ADMIN.equals(role.getName())) {
            throw new ProtectedRoleException(ADMIN);
        }
        return role;
    }

    // fails if any code doesn't exist, so a typo doesn't get silently dropped
    private List<Permission> findPermissions(Collection<String> codes) {
        Set<String> wanted = new TreeSet<>(codes);
        if (wanted.isEmpty()) {
            return List.of();
        }
        List<Permission> found = permissions.findAllByCodeIn(wanted);
        Set<String> missing = new TreeSet<>(wanted);
        missing.removeAll(found.stream().map(Permission::getCode).collect(Collectors.toSet()));
        if (!missing.isEmpty()) {
            throw new UnknownPermissionsException(missing);
        }
        return found;
    }

    // stored like the seeded ones: " catalog manager " becomes CATALOG_MANAGER
    static String normalizeName(String name) {
        return name.trim().replaceAll("\\s+", "_").toUpperCase(Locale.ROOT);
    }
}

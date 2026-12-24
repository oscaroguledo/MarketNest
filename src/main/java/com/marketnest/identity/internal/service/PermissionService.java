package com.marketnest.identity.internal.service;

import com.marketnest.identity.internal.entity.Permission;
import com.marketnest.identity.internal.entity.RolePermission;
import com.marketnest.identity.internal.entity.User;
import com.marketnest.identity.internal.entity.User.AccountStatus;
import com.marketnest.identity.internal.repository.PermissionRepository;
import com.marketnest.identity.internal.repository.UserRepository;
import com.marketnest.identity.internal.service.Exceptions.NotFoundException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// permissions themselves are added in migrations, this only reads them
@Service
@Transactional(readOnly = true)
public class PermissionService {

    private final PermissionRepository permissions;
    private final UserRepository users;

    public PermissionService(PermissionRepository permissions, UserRepository users) {
        this.permissions = permissions;
        this.users = users;
    }

    public List<Permission> getPermissions() {
        return permissions.findAll(Sort.by("code"));
    }

    public Permission getByCode(String code) {
        return permissions.findByCode(code).orElseThrow(() -> new NotFoundException("Permission", code));
    }

    // empty for customers, vendors, unknown users and accounts that aren't active
    public Set<String> getPermissionCodes(UUID userId) {
        return users.findWithPermissionsById(userId)
            .filter(user -> user.getStatus() == AccountStatus.ACTIVE)
            .map(User::getRole)
            .map(role -> role.getRolePermissions().stream()
                .map(RolePermission::getPermission)
                .map(Permission::getCode)
                .collect(Collectors.toUnmodifiableSet()))
            .orElse(Set.of());
    }

    public boolean hasPermission(UUID userId, String code) {
        return getPermissionCodes(userId).contains(code);
    }
}

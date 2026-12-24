package com.marketnest.identity.internal.repository;

import com.marketnest.identity.internal.entity.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    default Optional<User> findByEmail(String email) {
        return findByStoredEmail(User.normalizeEmail(email));
    }

    default boolean existsByEmail(String email) {
        return existsByStoredEmail(User.normalizeEmail(email));
    }

    // for login, loads role and permissions in one query
    default Optional<User> findWithPermissionsByEmail(String email) {
        return findWithPermissionsByStoredEmail(User.normalizeEmail(email));
    }

    @EntityGraph(attributePaths = "addresses")
    Optional<User> findWithAddressesById(UUID id);

    @EntityGraph(attributePaths = {"role", "role.rolePermissions", "role.rolePermissions.permission"})
    Optional<User> findWithPermissionsById(UUID id);

    boolean existsByUserType(User.UserType userType);

    boolean existsByRoleId(UUID roleId);

    // these expect a normalized email, use the methods above

    @Query("select u from User u where u.email = :email")
    Optional<User> findByStoredEmail(@Param("email") String email);

    @Query("select count(u) > 0 from User u where u.email = :email")
    boolean existsByStoredEmail(@Param("email") String email);

    @EntityGraph(attributePaths = {"role", "role.rolePermissions", "role.rolePermissions.permission"})
    @Query("select u from User u where u.email = :email")
    Optional<User> findWithPermissionsByStoredEmail(@Param("email") String email);
}

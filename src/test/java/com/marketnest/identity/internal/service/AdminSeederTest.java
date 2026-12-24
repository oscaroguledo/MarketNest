package com.marketnest.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.marketnest.identity.internal.entity.Role;
import com.marketnest.identity.internal.entity.User;
import com.marketnest.identity.internal.entity.User.UserType;
import com.marketnest.identity.internal.repository.RoleRepository;
import com.marketnest.identity.internal.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AdminSeederTest {

    @Mock
    private UserService userService;

    @Mock
    private UserRepository users;

    @Mock
    private RoleRepository roles;

    private AdminSeeder seeder(String email, String password) {
        return new AdminSeeder(userService, users, roles, email, password);
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    @Test
    void createsTheFirstAdmin() {
        Role admin = withId(new Role("ADMIN", null));
        User created = withId(new User("Admin", "User", "boss@example.com", "hash", UserType.STAFF));
        when(users.existsByUserType(UserType.STAFF)).thenReturn(false);
        when(roles.findByName("ADMIN")).thenReturn(Optional.of(admin));
        when(userService.createStaff("Admin", "User", "boss@example.com", "a-long-password", admin.getId()))
            .thenReturn(created);

        seeder("boss@example.com", "a-long-password").run(null);

        verify(userService).verifyEmail(created.getId());
    }

    @Test
    void doesNothingOnceThereAreStaff() {
        when(users.existsByUserType(UserType.STAFF)).thenReturn(true);

        seeder("boss@example.com", "a-long-password").run(null);

        verifyNoInteractions(userService, roles);
    }

    @Test
    void skipsWhenEmailOrPasswordIsMissing() {
        when(users.existsByUserType(UserType.STAFF)).thenReturn(false);

        seeder("", "a-long-password").run(null);
        seeder("boss@example.com", " ").run(null);

        verifyNoInteractions(userService, roles);
    }

    @Test
    void failsWhenTheAdminRoleIsMissing() {
        when(users.existsByUserType(UserType.STAFF)).thenReturn(false);
        when(roles.findByName("ADMIN")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> seeder("boss@example.com", "a-long-password").run(null))
            .isInstanceOf(IllegalStateException.class);
        verify(userService, never()).createStaff(any(), any(), any(), any(), any());
    }
}

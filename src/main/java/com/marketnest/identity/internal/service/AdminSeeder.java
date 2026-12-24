package com.marketnest.identity.internal.service;

import com.marketnest.identity.internal.entity.Role;
import com.marketnest.identity.internal.entity.User;
import com.marketnest.identity.internal.entity.User.UserType;
import com.marketnest.identity.internal.repository.RoleRepository;
import com.marketnest.identity.internal.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

// creates the first admin on startup, so someone can log in and create the other staff
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserService userService;
    private final UserRepository users;
    private final RoleRepository roles;
    private final String email;
    private final String password;

    public AdminSeeder(
        UserService userService,
        UserRepository users,
        RoleRepository roles,
        @Value("${marketnest.admin.email:}") String email,
        @Value("${marketnest.admin.password:}") String password
    ) {
        this.userService = userService;
        this.users = users;
        this.roles = roles;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByUserType(UserType.STAFF)) {
            return;
        }
        if (email.isBlank() || password.isBlank()) {
            log.warn("No staff users yet. Set ADMIN_EMAIL and ADMIN_PASSWORD to create the first admin.");
            return;
        }
        Role admin = roles.findByName("ADMIN")
            .orElseThrow(() -> new IllegalStateException("ADMIN role is missing, check the migrations"));

        User user = userService.createStaff("Admin", "User", email, password, admin.getId());
        userService.verifyEmail(user.getId());
        log.info("Created the first admin: {}", user.getEmail());
    }
}

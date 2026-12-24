package com.marketnest.identity.internal.service;

import com.marketnest.identity.internal.entity.Role;
import com.marketnest.identity.internal.entity.User;
import com.marketnest.identity.internal.entity.User.AccountStatus;
import com.marketnest.identity.internal.entity.User.UserType;
import com.marketnest.identity.internal.entity.UserAddress;
import com.marketnest.identity.internal.repository.RoleRepository;
import com.marketnest.identity.internal.repository.UserAddressRepository;
import com.marketnest.identity.internal.repository.UserRepository;
import com.marketnest.identity.internal.service.Exceptions.EmailAlreadyUsedException;
import com.marketnest.identity.internal.service.Exceptions.InvalidPasswordException;
import com.marketnest.identity.internal.service.Exceptions.NotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository users;
    private final UserAddressRepository addresses;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    public UserService(
        UserRepository users,
        UserAddressRepository addresses,
        RoleRepository roles,
        PasswordEncoder passwordEncoder
    ) {
        this.users = users;
        this.addresses = addresses;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
    }

    // Accounts

    // customers and vendors sign up themselves, staff go through createStaff
    @Transactional
    public User register(String firstName, String lastName, String email, String password, UserType type) {
        if (type == UserType.STAFF) {
            throw new IllegalArgumentException("Use createStaff for staff users");
        }
        return create(firstName, lastName, email, password, type, null);
    }

    @Transactional
    public User createStaff(String firstName, String lastName, String email, String password, UUID roleId) {
        return create(firstName, lastName, email, password, UserType.STAFF, getRole(roleId));
    }

    private User create(String firstName, String lastName, String email, String password, UserType type, Role role) {
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyUsedException(User.normalizeEmail(email));
        }
        User user = new User(firstName, lastName, email, passwordEncoder.encode(password), type);
        user.setRole(role);
        return users.save(user);
    }

    public User getById(UUID id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
    }

    public Optional<User> findByEmail(String email) {
        return users.findByEmail(email);
    }

    @Transactional
    public User updateProfile(UUID id, String firstName, String lastName, String phoneNumber, String language) {
        User user = getById(id);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setPhoneNumber(phoneNumber);
        user.setLanguage(language);
        return user;
    }

    // a new email has to be verified again
    @Transactional
    public User changeEmail(UUID id, String newEmail) {
        User user = getById(id);
        if (user.getEmail().equals(User.normalizeEmail(newEmail))) {
            return user;
        }
        if (users.existsByEmail(newEmail)) {
            throw new EmailAlreadyUsedException(User.normalizeEmail(newEmail));
        }
        user.setEmail(newEmail);
        user.setEmailVerified(false);
        return user;
    }

    @Transactional
    public void changePassword(UUID id, String currentPassword, String newPassword) {
        User user = getById(id);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new InvalidPasswordException();
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
    }

    public boolean checkPassword(User user, String password) {
        return passwordEncoder.matches(password, user.getPasswordHash());
    }

    @Transactional
    public User verifyEmail(UUID id) {
        User user = getById(id);
        user.setEmailVerified(true);
        if (user.getStatus() == AccountStatus.PENDING_VERIFICATION) {
            user.setStatus(AccountStatus.ACTIVE);
        }
        return user;
    }

    @Transactional
    public void recordLogin(UUID id) {
        getById(id).setLastLoginAt(Instant.now());
    }

    @Transactional
    public User changeStatus(UUID id, AccountStatus status) {
        User user = getById(id);
        user.setStatus(status);
        return user;
    }

    // Roles

    @Transactional
    public User assignRole(UUID userId, UUID roleId) {
        User user = getById(userId);
        if (!user.isStaff()) {
            throw new IllegalStateException("Only staff users can have a role");
        }
        user.setRole(getRole(roleId));
        return user;
    }

    @Transactional
    public User removeRole(UUID userId) {
        User user = getById(userId);
        user.setRole(null);
        return user;
    }

    private Role getRole(UUID roleId) {
        return roles.findById(roleId).orElseThrow(() -> new NotFoundException("Role", roleId));
    }

    // Addresses

    public List<UserAddress> getAddresses(UUID userId) {
        return addresses.findAllByUserIdOrderByCreatedAtAsc(userId);
    }

    @Transactional
    public UserAddress addAddress(UUID userId, AddressDetails details) {
        UserAddress address = details.toAddress();
        getWithAddresses(userId).addAddress(address);
        return address;
    }

    @Transactional
    public UserAddress updateAddress(UUID userId, UUID addressId, AddressDetails details) {
        UserAddress address = addresses.findByIdAndUserId(addressId, userId)
            .orElseThrow(() -> new NotFoundException("Address", addressId));
        details.applyTo(address);
        return address;
    }

    @Transactional
    public void removeAddress(UUID userId, UUID addressId) {
        User user = getWithAddresses(userId);
        user.removeAddress(findAddress(user, addressId));
    }

    @Transactional
    public void setDefaultAddress(UUID userId, UUID addressId) {
        User user = getWithAddresses(userId);
        user.setDefaultAddress(findAddress(user, addressId));
    }

    private User getWithAddresses(UUID userId) {
        return users.findWithAddressesById(userId).orElseThrow(() -> new NotFoundException("User", userId));
    }

    private UserAddress findAddress(User user, UUID addressId) {
        return user.getAddresses().stream()
            .filter(a -> a.getId().equals(addressId))
            .findFirst()
            .orElseThrow(() -> new NotFoundException("Address", addressId));
    }
}

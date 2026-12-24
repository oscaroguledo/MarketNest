package com.marketnest.identity.internal.entity;

import com.marketnest.shared.persistence.AuditableEntity;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
    name = "users",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_users_email", columnNames = "email")
    },
    indexes = {
        @Index(name = "idx_users_role_id", columnList = "role_id")
    },
    check = {
        @CheckConstraint(
            name = "ck_users_role_only_for_staff",
            constraint = "user_type = 'STAFF' OR role_id IS NULL"
        )
    }
)
public class User extends AuditableEntity {

    public enum UserType {
        CUSTOMER,
        VENDOR,
        STAFF
    }

    public enum AccountStatus {
        PENDING_VERIFICATION,
        ACTIVE,
        SUSPENDED,
        DEACTIVATED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // Personal Information

    @Column(nullable = false, length = 100)
    private String firstName;

    @Column(nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, length = 255)
    private String email;

    // e.g. +2348012345678
    @Column(length = 30)
    private String phoneNumber;

    @Column(nullable = false, length = 10)
    private String language = "en";

    // Account Type & Authorization

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserType userType;

    // staff only
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id", foreignKey = @ForeignKey(name = "fk_users_role"))
    private Role role;

    // Authentication

    @Column(nullable = false)
    private String passwordHash;

    @Column
    private Instant lastLoginAt;

    // Account Status

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AccountStatus status = AccountStatus.PENDING_VERIFICATION;

    @Column(nullable = false)
    private boolean emailVerified = false;

    // Address Book

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<UserAddress> addresses = new ArrayList<>();

    protected User() {
    }

    public User(String firstName, String lastName, String email, String passwordHash, UserType userType) {
        this.firstName = firstName;
        this.lastName = lastName;
        setEmail(email);
        this.passwordHash = passwordHash;
        this.userType = userType;
    }

    public boolean isStaff() {
        return userType == UserType.STAFF;
    }

    // staff get one address, customers and vendors as many as they want
    public boolean canAddAddress() {
        return !isStaff() || addresses.isEmpty();
    }

    // first address becomes the default
    public void addAddress(UserAddress address) {
        if (!canAddAddress()) {
            throw new IllegalStateException("Staff users can only have one address");
        }
        address.setUser(this);
        addresses.add(address);
        if (getDefaultAddress().isEmpty()) {
            address.setDefault(true);
        }
    }

    // if the default was removed, the oldest one left takes over
    public void removeAddress(UserAddress address) {
        if (!addresses.remove(address)) {
            throw new IllegalArgumentException("Address does not belong to this user");
        }
        if (address.isDefault() && !addresses.isEmpty()) {
            addresses.getFirst().setDefault(true);
        }
    }

    public void setDefaultAddress(UserAddress address) {
        if (!addresses.contains(address)) {
            throw new IllegalArgumentException("Address does not belong to this user");
        }
        for (UserAddress a : addresses) {
            a.setDefault(a == address);
        }
    }

    public Optional<UserAddress> getDefaultAddress() {
        return addresses.stream().filter(UserAddress::isDefault).findFirst();
    }

    public List<UserAddress> getAddresses() {
        return Collections.unmodifiableList(addresses);
    }

    @PrePersist
    @PreUpdate
    protected void validate() {
        validateRole();
    }

    private void validateRole() {
        if (!isStaff() && role != null) {
            throw new IllegalStateException("Only STAFF users can have a role; got " + userType);
        }
    }

    public UUID getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = normalizeEmail(email);
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber == null || phoneNumber.isBlank() ? null : phoneNumber.trim();
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public UserType getUserType() {
        return userType;
    }

    public void setUserType(UserType userType) {
        if (userType == UserType.STAFF && addresses.size() > 1) {
            throw new IllegalStateException("Staff users can only have one address, remove the others first");
        }
        this.userType = userType;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(Instant lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public void setStatus(AccountStatus status) {
        this.status = status;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }
}

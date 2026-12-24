package com.marketnest.identity.internal.entity;

import com.marketnest.shared.persistence.AuditableEntity;
import jakarta.persistence.*;
import java.util.Locale;
import java.util.UUID;

/**
 * One entry in a user's address book. Add, remove and set the default through
 * {@link User} ({@code addAddress}, {@code removeAddress}, {@code setDefaultAddress}),
 * which keeps at most one default address per user.
 */
@Entity
@Table(
    name = "user_addresses",
    indexes = {
        // Foreign key: loading a user's address book, and deleting a user.
        @Index(name = "idx_user_addresses_user_id", columnList = "user_id")
    }
)
public class UserAddress extends AuditableEntity {

    /** What the address can be used for. BOTH counts as billing and as delivery. */
    public enum AddressType {
        BILLING,
        DELIVERY,
        BOTH;

        public boolean isBilling() {
            return this == BILLING || this == BOTH;
        }

        public boolean isDelivery() {
            return this == DELIVERY || this == BOTH;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "user_id",
        nullable = false,
        updatable = false,
        foreignKey = @ForeignKey(name = "fk_user_addresses_user")
    )
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AddressType type;


    // Address

    @Column(nullable = false, length = 255)
    private String addressLine1;

    @Column(length = 255)
    private String addressLine2;

    @Column(nullable = false, length = 100)
    private String city;

    /** State, province or region; not every country has one. */
    @Column(length = 100)
    private String state;

    /** Not every country uses postal codes. */
    @Column(length = 20)
    private String postalCode;

    /** ISO 3166-1 alpha-2 code, e.g. "NG", "GB", "US". */
    @Column(nullable = false, length = 2)
    private String countryCode;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault = false;

    /** Required by JPA. */
    protected UserAddress() {
    }

    public UserAddress(
        AddressType type,
        String addressLine1,
        String city,
        String countryCode
    ) {
        this.type = type;
        this.addressLine1 = addressLine1;
        this.city = city;
        setCountryCode(countryCode);
    }

    // Only User changes these, so it can keep the one-default rule.

    void setUser(User user) {
        this.user = user;
    }

    void setDefault(boolean isDefault) {
        this.isDefault = isDefault;
    }

    // Getters & Setters

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public AddressType getType() {
        return type;
    }

    public void setType(AddressType type) {
        this.type = type;
    }


    public String getAddressLine1() {
        return addressLine1;
    }

    public void setAddressLine1(String addressLine1) {
        this.addressLine1 = addressLine1;
    }

    public String getAddressLine2() {
        return addressLine2;
    }

    public void setAddressLine2(String addressLine2) {
        this.addressLine2 = addressLine2;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public void setPostalCode(String postalCode) {
        this.postalCode = postalCode;
    }

    public String getCountryCode() {
        return countryCode;
    }

    /** Stored uppercase, e.g. "ng" becomes "NG". */
    public void setCountryCode(String countryCode) {
        this.countryCode = countryCode == null ? null : countryCode.trim().toUpperCase(Locale.ROOT);
    }

    public boolean isDefault() {
        return isDefault;
    }
}

package com.marketnest.identity.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.marketnest.identity.internal.entity.User.UserType;
import com.marketnest.identity.internal.entity.UserAddress.AddressType;
import org.junit.jupiter.api.Test;

class UserTest {

    private User user(UserType type) {
        return new User("Ada", "Obi", "ada@example.com", "hash", type);
    }

    private UserAddress address(String line1) {
        return new UserAddress(AddressType.BOTH, line1, "Lagos", "NG");
    }

    @Test
    void storesEmailTrimmedAndLowercase() {
        User user = new User("Ada", "Obi", "  Ada.Obi@Example.COM ", "hash", UserType.CUSTOMER);
        assertThat(user.getEmail()).isEqualTo("ada.obi@example.com");

        user.setEmail("NEW@Example.com");
        assertThat(user.getEmail()).isEqualTo("new@example.com");
    }

    @Test
    void normalizeEmailHandlesNull() {
        assertThat(User.normalizeEmail(null)).isNull();
    }

    @Test
    void blankPhoneNumberIsStoredAsNull() {
        User user = user(UserType.CUSTOMER);

        user.setPhoneNumber("   ");
        assertThat(user.getPhoneNumber()).isNull();

        user.setPhoneNumber(" +2348012345678 ");
        assertThat(user.getPhoneNumber()).isEqualTo("+2348012345678");
    }

    @Test
    void onlyStaffCanHaveARole() {
        User customer = user(UserType.CUSTOMER);
        customer.setRole(new Role("ADMIN", null));

        assertThatThrownBy(customer::validate).isInstanceOf(IllegalStateException.class);

        User staff = user(UserType.STAFF);
        staff.setRole(new Role("ADMIN", null));
        staff.validate();
    }

    @Test
    void firstAddressBecomesTheDefault() {
        User user = user(UserType.CUSTOMER);
        UserAddress home = address("1 Allen Avenue");
        UserAddress office = address("2 Awolowo Road");

        user.addAddress(home);
        user.addAddress(office);

        assertThat(home.isDefault()).isTrue();
        assertThat(office.isDefault()).isFalse();
        assertThat(home.getUser()).isSameAs(user);
    }

    @Test
    void setDefaultAddressMovesTheFlag() {
        User user = user(UserType.CUSTOMER);
        UserAddress home = address("1 Allen Avenue");
        UserAddress office = address("2 Awolowo Road");
        user.addAddress(home);
        user.addAddress(office);

        user.setDefaultAddress(office);

        assertThat(home.isDefault()).isFalse();
        assertThat(office.isDefault()).isTrue();
        assertThat(user.getDefaultAddress()).containsSame(office);
    }

    @Test
    void removingTheDefaultPromotesTheOldestLeft() {
        User user = user(UserType.CUSTOMER);
        UserAddress home = address("1 Allen Avenue");
        UserAddress office = address("2 Awolowo Road");
        UserAddress shop = address("3 Broad Street");
        user.addAddress(home);
        user.addAddress(office);
        user.addAddress(shop);

        user.removeAddress(home);

        assertThat(user.getAddresses()).containsExactly(office, shop);
        assertThat(user.getDefaultAddress()).containsSame(office);
    }

    @Test
    void removingTheLastAddressLeavesNoDefault() {
        User user = user(UserType.CUSTOMER);
        UserAddress home = address("1 Allen Avenue");
        user.addAddress(home);

        user.removeAddress(home);

        assertThat(user.getAddresses()).isEmpty();
        assertThat(user.getDefaultAddress()).isEmpty();
    }

    @Test
    void rejectsAddressesFromAnotherUser() {
        User user = user(UserType.CUSTOMER);
        UserAddress someoneElses = address("9 Marina Road");

        assertThatThrownBy(() -> user.setDefaultAddress(someoneElses))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> user.removeAddress(someoneElses))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void addressListIsReadOnly() {
        User user = user(UserType.CUSTOMER);

        assertThatThrownBy(() -> user.getAddresses().add(address("1 Allen Avenue")))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void customersAndVendorsCanHaveManyAddresses() {
        for (UserType type : new UserType[] {UserType.CUSTOMER, UserType.VENDOR}) {
            User user = user(type);
            user.addAddress(address("1 Allen Avenue"));
            user.addAddress(address("2 Awolowo Road"));

            assertThat(user.getAddresses()).hasSize(2);
            assertThat(user.canAddAddress()).isTrue();
        }
    }

    @Test
    void staffCanHaveOnlyOneAddress() {
        User staff = user(UserType.STAFF);
        staff.addAddress(address("1 Allen Avenue"));

        assertThat(staff.canAddAddress()).isFalse();
        assertThatThrownBy(() -> staff.addAddress(address("2 Awolowo Road")))
            .isInstanceOf(IllegalStateException.class);
        assertThat(staff.getAddresses()).hasSize(1);
    }

    @Test
    void userWithManyAddressesCannotBecomeStaff() {
        User user = user(UserType.CUSTOMER);
        user.addAddress(address("1 Allen Avenue"));
        user.addAddress(address("2 Awolowo Road"));

        assertThatThrownBy(() -> user.setUserType(UserType.STAFF))
            .isInstanceOf(IllegalStateException.class);
        assertThat(user.getUserType()).isEqualTo(UserType.CUSTOMER);
    }

    @Test
    void userWithOneAddressCanBecomeStaff() {
        User user = user(UserType.CUSTOMER);
        user.addAddress(address("1 Allen Avenue"));

        user.setUserType(UserType.STAFF);

        assertThat(user.isStaff()).isTrue();
    }
}

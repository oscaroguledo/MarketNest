package com.marketnest.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marketnest.identity.internal.entity.Role;
import com.marketnest.identity.internal.entity.User;
import com.marketnest.identity.internal.entity.User.AccountStatus;
import com.marketnest.identity.internal.entity.User.UserType;
import com.marketnest.identity.internal.entity.UserAddress;
import com.marketnest.identity.internal.entity.UserAddress.AddressType;
import com.marketnest.identity.internal.repository.RoleRepository;
import com.marketnest.identity.internal.repository.UserAddressRepository;
import com.marketnest.identity.internal.repository.UserRepository;
import com.marketnest.identity.internal.service.Exceptions.EmailAlreadyUsedException;
import com.marketnest.identity.internal.service.Exceptions.InvalidPasswordException;
import com.marketnest.identity.internal.service.Exceptions.NotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository users;

    @Mock
    private UserAddressRepository addresses;

    @Mock
    private RoleRepository roles;

    private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(users, addresses, roles, passwordEncoder);
    }

    // ids normally come from the database
    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private User existing(UserType type) {
        User user = withId(new User("Ada", "Obi", "ada@example.com", passwordEncoder.encode("old-pass"), type));
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        return user;
    }

    private User existingWithAddresses(UserType type, UserAddress... list) {
        User user = withId(new User("Ada", "Obi", "ada@example.com", "hash", type));
        for (UserAddress address : list) {
            user.addAddress(withId(address));
        }
        when(users.findWithAddressesById(user.getId())).thenReturn(Optional.of(user));
        return user;
    }

    private static UserAddress address(String line1) {
        return new UserAddress(AddressType.BOTH, line1, "Lagos", "NG");
    }

    private static AddressDetails details(String line1) {
        return new AddressDetails(AddressType.DELIVERY, line1, "Flat 2", "Lagos", "Lagos State", "100001", "ng");
    }

    // Accounts

    @Test
    void registerCreatesACustomerWithAHashedPassword() {
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User user = service.register("Ada", "Obi", " Ada@Example.com ", "secret-pass", UserType.CUSTOMER);

        assertThat(user.getEmail()).isEqualTo("ada@example.com");
        assertThat(user.getUserType()).isEqualTo(UserType.CUSTOMER);
        assertThat(user.getPasswordHash()).isNotEqualTo("secret-pass").startsWith("{bcrypt}");
        assertThat(passwordEncoder.matches("secret-pass", user.getPasswordHash())).isTrue();
        assertThat(user.getRole()).isNull();
        verify(users).save(user);
    }

    @Test
    void registerWorksForVendors() {
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User user = service.register("Ada", "Obi", "ada@example.com", "secret-pass", UserType.VENDOR);

        assertThat(user.getUserType()).isEqualTo(UserType.VENDOR);
    }

    @Test
    void registerRefusesStaff() {
        assertThatThrownBy(() -> service.register("Ada", "Obi", "ada@example.com", "pass", UserType.STAFF))
            .isInstanceOf(IllegalArgumentException.class);
        verify(users, never()).save(any());
    }

    @Test
    void registerRefusesAnEmailInUse() {
        when(users.existsByEmail("Ada@Example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register("Ada", "Obi", "Ada@Example.com", "pass", UserType.CUSTOMER))
            .isInstanceOf(EmailAlreadyUsedException.class)
            .hasMessageContaining("ada@example.com");
        verify(users, never()).save(any());
    }

    @Test
    void createStaffGivesThemTheRole() {
        Role admin = withId(new Role("ADMIN", null));
        when(roles.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User staff = service.createStaff("Chidi", "Eze", "chidi@example.com", "secret-pass", admin.getId());

        assertThat(staff.isStaff()).isTrue();
        assertThat(staff.getRole()).isSameAs(admin);
    }

    @Test
    void createStaffWithUnknownRole() {
        UUID roleId = UUID.randomUUID();
        when(roles.findById(roleId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createStaff("Chidi", "Eze", "chidi@example.com", "pass", roleId))
            .isInstanceOf(NotFoundException.class);
        verify(users, never()).save(any());
    }

    @Test
    void getByIdWithUnknownUser() {
        UUID id = UUID.randomUUID();
        when(users.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(id))
            .isInstanceOf(NotFoundException.class)
            .hasMessageContaining(id.toString());
    }

    @Test
    void updateProfile() {
        User user = existing(UserType.CUSTOMER);

        service.updateProfile(user.getId(), "Adaeze", "Okafor", "+2348012345678", "fr");

        assertThat(user.getFirstName()).isEqualTo("Adaeze");
        assertThat(user.getLastName()).isEqualTo("Okafor");
        assertThat(user.getPhoneNumber()).isEqualTo("+2348012345678");
        assertThat(user.getLanguage()).isEqualTo("fr");
    }

    @Test
    void changeEmailMarksItUnverified() {
        User user = existing(UserType.CUSTOMER);
        user.setEmailVerified(true);

        service.changeEmail(user.getId(), "New@Example.com");

        assertThat(user.getEmail()).isEqualTo("new@example.com");
        assertThat(user.isEmailVerified()).isFalse();
    }

    @Test
    void changeEmailToTheSameEmailDoesNothing() {
        User user = existing(UserType.CUSTOMER);
        user.setEmailVerified(true);

        service.changeEmail(user.getId(), " ADA@example.com");

        assertThat(user.isEmailVerified()).isTrue();
        verify(users, never()).existsByEmail(any());
    }

    @Test
    void changeEmailRefusesAnEmailInUse() {
        User user = existing(UserType.CUSTOMER);
        when(users.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.changeEmail(user.getId(), "taken@example.com"))
            .isInstanceOf(EmailAlreadyUsedException.class);
        assertThat(user.getEmail()).isEqualTo("ada@example.com");
    }

    @Test
    void changePassword() {
        User user = existing(UserType.CUSTOMER);

        service.changePassword(user.getId(), "old-pass", "new-pass");

        assertThat(passwordEncoder.matches("new-pass", user.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches("old-pass", user.getPasswordHash())).isFalse();
    }

    @Test
    void changePasswordRefusesTheWrongCurrentPassword() {
        User user = existing(UserType.CUSTOMER);
        String before = user.getPasswordHash();

        assertThatThrownBy(() -> service.changePassword(user.getId(), "wrong", "new-pass"))
            .isInstanceOf(InvalidPasswordException.class);
        assertThat(user.getPasswordHash()).isEqualTo(before);
    }

    @Test
    void checkPassword() {
        User user = withId(new User("Ada", "Obi", "ada@example.com", passwordEncoder.encode("secret"), UserType.CUSTOMER));

        assertThat(service.checkPassword(user, "secret")).isTrue();
        assertThat(service.checkPassword(user, "Secret")).isFalse();
    }

    @Test
    void verifyEmailActivatesAPendingAccount() {
        User user = existing(UserType.CUSTOMER);

        service.verifyEmail(user.getId());

        assertThat(user.isEmailVerified()).isTrue();
        assertThat(user.getStatus()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void verifyEmailDoesNotReactivateASuspendedAccount() {
        User user = existing(UserType.CUSTOMER);
        user.setStatus(AccountStatus.SUSPENDED);

        service.verifyEmail(user.getId());

        assertThat(user.isEmailVerified()).isTrue();
        assertThat(user.getStatus()).isEqualTo(AccountStatus.SUSPENDED);
    }

    @Test
    void recordLogin() {
        User user = existing(UserType.CUSTOMER);

        service.recordLogin(user.getId());

        assertThat(user.getLastLoginAt()).isNotNull();
    }

    @Test
    void changeStatus() {
        User user = existing(UserType.CUSTOMER);

        service.changeStatus(user.getId(), AccountStatus.SUSPENDED);

        assertThat(user.getStatus()).isEqualTo(AccountStatus.SUSPENDED);
    }

    // Roles

    @Test
    void assignRoleToStaff() {
        User staff = existing(UserType.STAFF);
        Role support = withId(new Role("SUPPORT", null));
        when(roles.findById(support.getId())).thenReturn(Optional.of(support));

        service.assignRole(staff.getId(), support.getId());

        assertThat(staff.getRole()).isSameAs(support);
    }

    @Test
    void assignRoleRefusesCustomers() {
        User customer = existing(UserType.CUSTOMER);

        assertThatThrownBy(() -> service.assignRole(customer.getId(), UUID.randomUUID()))
            .isInstanceOf(IllegalStateException.class);
        assertThat(customer.getRole()).isNull();
    }

    @Test
    void removeRole() {
        User staff = existing(UserType.STAFF);
        staff.setRole(new Role("ADMIN", null));

        service.removeRole(staff.getId());

        assertThat(staff.getRole()).isNull();
    }

    // Addresses

    @Test
    void getAddresses() {
        UUID userId = UUID.randomUUID();
        List<UserAddress> list = List.of(address("1 Allen Avenue"));
        when(addresses.findAllByUserIdOrderByCreatedAtAsc(userId)).thenReturn(list);

        assertThat(service.getAddresses(userId)).isSameAs(list);
    }

    @Test
    void addAddress() {
        User user = existingWithAddresses(UserType.CUSTOMER);

        UserAddress address = service.addAddress(user.getId(), details("1 Allen Avenue"));

        assertThat(user.getAddresses()).containsExactly(address);
        assertThat(address.isDefault()).isTrue();
        assertThat(address.getType()).isEqualTo(AddressType.DELIVERY);
        assertThat(address.getAddressLine2()).isEqualTo("Flat 2");
        assertThat(address.getState()).isEqualTo("Lagos State");
        assertThat(address.getPostalCode()).isEqualTo("100001");
        assertThat(address.getCountryCode()).isEqualTo("NG");
    }

    @Test
    void addAddressRefusesASecondOneForStaff() {
        User staff = existingWithAddresses(UserType.STAFF, address("1 Allen Avenue"));

        assertThatThrownBy(() -> service.addAddress(staff.getId(), details("2 Awolowo Road")))
            .isInstanceOf(IllegalStateException.class);
        assertThat(staff.getAddresses()).hasSize(1);
    }

    @Test
    void addAddressForUnknownUser() {
        UUID id = UUID.randomUUID();
        when(users.findWithAddressesById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addAddress(id, details("1 Allen Avenue")))
            .isInstanceOf(NotFoundException.class);
    }

    @Test
    void updateAddress() {
        UUID userId = UUID.randomUUID();
        UserAddress address = withId(address("1 Allen Avenue"));
        when(addresses.findByIdAndUserId(address.getId(), userId)).thenReturn(Optional.of(address));

        service.updateAddress(userId, address.getId(), details("5 Ring Road"));

        assertThat(address.getAddressLine1()).isEqualTo("5 Ring Road");
        assertThat(address.getType()).isEqualTo(AddressType.DELIVERY);
        assertThat(address.getCountryCode()).isEqualTo("NG");
    }

    @Test
    void updateAddressOfSomeoneElse() {
        UUID userId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        when(addresses.findByIdAndUserId(addressId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateAddress(userId, addressId, details("5 Ring Road")))
            .isInstanceOf(NotFoundException.class);
    }

    @Test
    void removeAddress() {
        UserAddress home = address("1 Allen Avenue");
        UserAddress office = address("2 Awolowo Road");
        User user = existingWithAddresses(UserType.CUSTOMER, home, office);

        service.removeAddress(user.getId(), home.getId());

        assertThat(user.getAddresses()).containsExactly(office);
        assertThat(office.isDefault()).isTrue();
    }

    @Test
    void removeAddressThatIsNotTheirs() {
        User user = existingWithAddresses(UserType.CUSTOMER, address("1 Allen Avenue"));

        assertThatThrownBy(() -> service.removeAddress(user.getId(), UUID.randomUUID()))
            .isInstanceOf(NotFoundException.class);
        assertThat(user.getAddresses()).hasSize(1);
    }

    @Test
    void setDefaultAddress() {
        UserAddress home = address("1 Allen Avenue");
        UserAddress office = address("2 Awolowo Road");
        User user = existingWithAddresses(UserType.CUSTOMER, home, office);

        service.setDefaultAddress(user.getId(), office.getId());

        assertThat(office.isDefault()).isTrue();
        assertThat(home.isDefault()).isFalse();
    }

    @Test
    void setDefaultAddressThatIsNotTheirs() {
        User user = existingWithAddresses(UserType.CUSTOMER, address("1 Allen Avenue"));

        assertThatThrownBy(() -> service.setDefaultAddress(user.getId(), UUID.randomUUID()))
            .isInstanceOf(NotFoundException.class);
    }
}

package com.marketnest.identity.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.marketnest.identity.internal.entity.User;
import com.marketnest.identity.internal.entity.User.UserType;
import com.marketnest.identity.internal.entity.UserAddress;
import com.marketnest.identity.internal.entity.UserAddress.AddressType;
import com.marketnest.shared.persistence.JpaAuditingConfig;
import com.marketnest.shared.persistence.PostgresContainerConfig;
import jakarta.persistence.PersistenceException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({PostgresContainerConfig.class, JpaAuditingConfig.class})
class UserAddressRepositoryTest {

    @Autowired
    private UserAddressRepository addresses;

    @Autowired
    private TestEntityManager em;

    private User customer(String email) {
        return em.persistAndFlush(new User("Ada", "Obi", email, "hash", UserType.CUSTOMER));
    }

    // flushed one at a time so each gets its own created_at
    private UserAddress add(User user, String line1) {
        UserAddress address = new UserAddress(AddressType.BOTH, line1, "Lagos", "NG");
        user.addAddress(address);
        em.flush();
        return address;
    }

    // the one-default rule is deferred to commit, tests roll back, so check it now
    private void checkConstraintsNow() {
        em.getEntityManager().createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
    }

    @Test
    void findAllByUserIdReturnsOldestFirst() {
        User user = customer("ada@example.com");
        add(user, "1 Allen Avenue");
        add(user, "2 Awolowo Road");
        add(user, "3 Broad Street");
        em.clear();

        assertThat(addresses.findAllByUserIdOrderByCreatedAtAsc(user.getId()))
            .extracting(UserAddress::getAddressLine1)
            .containsExactly("1 Allen Avenue", "2 Awolowo Road", "3 Broad Street");
    }

    @Test
    void findAllByUserIdOnlyReturnsThatUsersAddresses() {
        User ada = customer("ada@example.com");
        User chidi = customer("chidi@example.com");
        add(ada, "1 Allen Avenue");
        add(chidi, "9 Marina Road");
        em.clear();

        assertThat(addresses.findAllByUserIdOrderByCreatedAtAsc(ada.getId()))
            .extracting(UserAddress::getAddressLine1)
            .containsExactly("1 Allen Avenue");
    }

    @Test
    void findAllByUserIdWithNoAddresses() {
        User user = customer("ada@example.com");
        em.clear();

        assertThat(addresses.findAllByUserIdOrderByCreatedAtAsc(user.getId())).isEmpty();
    }

    @Test
    void findByIdAndUserIdFindsYourOwnAddress() {
        User user = customer("ada@example.com");
        UUID id = add(user, "1 Allen Avenue").getId();
        em.clear();

        assertThat(addresses.findByIdAndUserId(id, user.getId())).isPresent();
    }

    @Test
    void findByIdAndUserIdHidesSomeoneElsesAddress() {
        User ada = customer("ada@example.com");
        User chidi = customer("chidi@example.com");
        UUID chidisAddress = add(chidi, "9 Marina Road").getId();
        em.clear();

        assertThat(addresses.findByIdAndUserId(chidisAddress, ada.getId())).isEmpty();
    }

    @Test
    void findDefaultByUserId() {
        User user = customer("ada@example.com");
        add(user, "1 Allen Avenue");
        add(user, "2 Awolowo Road");
        em.clear();

        assertThat(addresses.findDefaultByUserId(user.getId()))
            .get()
            .extracting(UserAddress::getAddressLine1)
            .isEqualTo("1 Allen Avenue");
    }

    @Test
    void findDefaultByUserIdWithNoAddresses() {
        User user = customer("ada@example.com");
        em.clear();

        assertThat(addresses.findDefaultByUserId(user.getId())).isEmpty();
    }

    @Test
    void switchingTheDefaultIsSaved() {
        User user = customer("ada@example.com");
        add(user, "1 Allen Avenue");
        UserAddress office = add(user, "2 Awolowo Road");

        user.setDefaultAddress(office);
        em.flush();
        checkConstraintsNow();
        em.clear();

        assertThat(addresses.findDefaultByUserId(user.getId()))
            .get()
            .extracting(UserAddress::getAddressLine1)
            .isEqualTo("2 Awolowo Road");
    }

    @Test
    void databaseRejectsTwoDefaults() {
        User user = customer("ada@example.com");
        add(user, "1 Allen Avenue");
        UserAddress office = add(user, "2 Awolowo Road");
        em.clear();

        em.getEntityManager()
            .createNativeQuery("UPDATE user_addresses SET is_default = true WHERE id = :id")
            .setParameter("id", office.getId())
            .executeUpdate();

        assertThatThrownBy(this::checkConstraintsNow).isInstanceOf(PersistenceException.class);
    }

    @Test
    void removingAnAddressDeletesIt() {
        User user = customer("ada@example.com");
        UserAddress home = add(user, "1 Allen Avenue");
        add(user, "2 Awolowo Road");

        user.removeAddress(home);
        em.flush();
        em.clear();

        assertThat(addresses.findById(home.getId())).isEmpty();
        assertThat(addresses.findDefaultByUserId(user.getId()))
            .get()
            .extracting(UserAddress::getAddressLine1)
            .isEqualTo("2 Awolowo Road");
    }

    @Test
    void storesCountryCodeUppercase() {
        User user = customer("ada@example.com");
        UserAddress address = new UserAddress(AddressType.BILLING, "1 Allen Avenue", "Lagos", " ng ");
        user.addAddress(address);
        em.flush();
        em.clear();

        assertThat(addresses.findById(address.getId()))
            .get()
            .extracting(UserAddress::getCountryCode)
            .isEqualTo("NG");
    }
}

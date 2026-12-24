package com.marketnest.identity.internal.service;

import com.marketnest.identity.internal.entity.UserAddress;
import com.marketnest.identity.internal.entity.UserAddress.AddressType;

public record AddressDetails(
    AddressType type,
    String addressLine1,
    String addressLine2,
    String city,
    String state,
    String postalCode,
    String countryCode
) {

    UserAddress toAddress() {
        UserAddress address = new UserAddress(type, addressLine1, city, countryCode);
        applyTo(address);
        return address;
    }

    void applyTo(UserAddress address) {
        address.setType(type);
        address.setAddressLine1(addressLine1);
        address.setAddressLine2(addressLine2);
        address.setCity(city);
        address.setState(state);
        address.setPostalCode(postalCode);
        address.setCountryCode(countryCode);
    }
}

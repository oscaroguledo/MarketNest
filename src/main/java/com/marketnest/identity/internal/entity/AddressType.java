package com.marketnest.identity.internal.entity;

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

package com.teamon5.livepick.cart.domain.models;

public final class Quantity {
    public final int value;

    public Quantity(int value) {
        if (value < 1) throw new IllegalArgumentException("Invalid Quantity");
        this.value = value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Quantity && value == ((Quantity) other).value;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(value);
    }
}

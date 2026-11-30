package com.teamon5.livepick.cart.domain.models;

import java.util.Objects;
import java.util.UUID;

// Immutable snapshot. CartShop owns changes to the item.
public final class CartItem {
    public final UUID id;
    public final UUID productId;
    public final UUID combinationId;
    public final Quantity quantity;
    public final boolean selected;

    CartItem(UUID id, UUID productId, UUID combinationId, Quantity quantity, boolean selected) {
        this.id = Objects.requireNonNull(id);
        this.productId = Objects.requireNonNull(productId);
        this.combinationId = Objects.requireNonNull(combinationId);
        this.quantity = Objects.requireNonNull(quantity);
        this.selected = selected;
    }

    CartItem update(UUID combination, Quantity count, boolean selection) {
        return new CartItem(id, productId, combination, count, selection);
    }
}

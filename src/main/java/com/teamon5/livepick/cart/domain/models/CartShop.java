package com.teamon5.livepick.cart.domain.models;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class CartShop {
  public final UUID id;
  public final UUID userId;
  public final UUID shopId;
  private UUID userCouponId;
  private final Map<UUID, CartItem> items = new LinkedHashMap<>();

  public CartShop(UUID id, UUID userId, UUID shopId) {
    this.id = Objects.requireNonNull(id);
    this.userId = Objects.requireNonNull(userId);
    this.shopId = Objects.requireNonNull(shopId);
  }

  public List<CartItem> items() {
    return List.copyOf(items.values());
  }

  public static CartShop restore(UUID id, UUID userId, UUID shopId, List<CartItem> items) {
    CartShop cart = new CartShop(id, userId, shopId);
    items.forEach(cart::save);
    return cart;
  }

  public Optional<UUID> coupon() {
    return Optional.ofNullable(userCouponId);
  }

  public void selectCoupon(UUID issuedCouponId) {
    userCouponId = Objects.requireNonNull(issuedCouponId);
  }

  public void clearCoupon() {
    userCouponId = null;
  }

  private CartItem requireItem(UUID id) {
    return Objects.requireNonNull(items.get(id), "Unknown cart item");
  }

  private CartItem matching(UUID product, UUID combination) {
    return items.values().stream()
        .filter(i -> i.productId.equals(product) && i.combinationId.equals(combination))
        .findFirst()
        .orElse(null);
  }

  private CartItem save(CartItem item) {
    items.put(item.id, item);
    return item;
  }

  public CartItem add(UUID product, UUID combination, Quantity count) {
    CartItem existing = matching(product, combination);
    if (existing == null) {
      return save(new CartItem(UUID.randomUUID(), product, combination, count, true));
    }
    Quantity total = new Quantity(Math.addExact(existing.quantity.value, count.value));
    return save(existing.update(combination, total, existing.selected));
  }

  public CartItem change(UUID itemId, UUID combination, Quantity count) {
    CartItem current = requireItem(itemId);
    CartItem target = matching(current.productId, combination);
    if (target == null || target.id.equals(itemId)) {
      return save(current.update(combination, count, current.selected));
    }
    Quantity total = new Quantity(Math.addExact(target.quantity.value, count.value));
    items.remove(itemId);
    return save(target.update(combination, total, current.selected || target.selected));
  }

  public void select(UUID itemId, boolean selected) {
    CartItem item = requireItem(itemId);
    save(item.update(item.combinationId, item.quantity, selected));
  }

  public void remove(UUID itemId) {
    items.remove(itemId);
  }
}

package com.teamon5.livepick.cart.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class CartReadModel {
  private CartReadModel() {}
  public enum Availability { AVAILABLE, OUT_OF_STOCK, NOT_FOR_SALE }
  public enum Mode { MANUAL, AUTO, NONE }
  public static class ShippingPolicyUnavailable extends RuntimeException {}

  public record Product(String optionUuid, String optionLabel, String productUuid,
      String productName, long shopId, String representativeImageUrl, long regularPrice,
      long salePrice, int stock, boolean selling) {}

  public record Item(String uuid, String shopUuid, String productUuid, String optionUuid,
      int quantity, boolean selected) {}

  public record Shop(String uuid, long shopId, String shopPublicId, String name, Long couponId,
      String couponMode, Long baseFee, Long freeThreshold, String deliveryDescription) {}

  public record Coupon(long id, String name, String discountType, BigDecimal discountAmount,
      BigDecimal discountRate, BigDecimal maxDiscount, BigDecimal minAmount, boolean active,
      String issueStatus, LocalDateTime startsAt, LocalDateTime endsAt,
      LocalDateTime expiredAt, boolean liveRestricted) {}
  public record ItemView(String cartItemId, String productId, String optionCombinationId,
      String productName, String optionLabel, int quantity, boolean selected, String imageUrl,
      Availability availability, long regularUnitPrice, long saleUnitPrice, long lineAmount,
      String deliveryDescription) {}

  public record Total(
      long itemsAmount, long shippingAmount, long couponDiscount, long estimatedPayableAmount) {
    static Total of(long items, long shipping, long discount) {
      return new Total(items, shipping, discount, items + shipping - discount);
    }
  }

  public record ShippingPolicy(String type, long baseFee, Long freeShippingThreshold) {}

  private record Discount(String id, String name, long amount) {}

  public record SelectedCoupon(Mode mode, int ownedCouponCount, String appliedUserCouponId,
      String appliedCouponName, long discountAmount) {}

  public record ShopView(String cartShopId, String shopId, String shopName, boolean selected,
      List<ItemView> items, ShippingPolicy shippingPolicy, SelectedCoupon coupon, Total totals) {}

  public record CartView(long itemCount, long selectedItemCount, boolean allSelected,
      long soldOutItemCount, boolean canCheckout, List<ShopView> shops, Total totals) {}
  public static CartView assemble(List<Item> items, Map<String, Product> products,
      List<Shop> source, Map<Long, List<Coupon>> issued, LocalDateTime now) {
    var shops = new ArrayList<ShopView>();
    for (Shop shop : source) {
      List<ItemView> views = views(shop, items, products);
      if (views.isEmpty()) {
        continue;
      }
      ShippingPolicy policy = shippingPolicy(shop);
      long subtotal = selectedSubtotal(views);
      boolean anySelected = views.stream().anyMatch(ItemView::selected);
      long shipping =
          !anySelected
                  || (policy.freeShippingThreshold() != null
                      && subtotal >= policy.freeShippingThreshold())
              ? 0
              : policy.baseFee();
      List<Coupon> coupons = issued.getOrDefault(shop.shopId(), List.of());
      Mode mode = Mode.valueOf(shop.couponMode());
      List<Discount> discounts = coupons.stream().map(c -> evaluate(c, subtotal, now))
          .filter(c -> c.amount() > 0).toList();
      Discount chosen = switch (mode) {
        case AUTO -> discounts.stream().max(Comparator.comparingLong(Discount::amount)).orElse(null);
        case MANUAL -> discounts.stream().filter(c -> c.id().equals(Objects.toString(shop.couponId(), null)))
            .findFirst().orElse(null);
        case NONE -> null;
      };
      SelectedCoupon applied = new SelectedCoupon(mode, coupons.size(),
          chosen == null ? null : chosen.id(), chosen == null ? null : chosen.name(),
          chosen == null ? 0 : chosen.amount());
      shops.add(
          new ShopView(
              shop.uuid(),
              shop.shopPublicId(),
              shop.name(),
              allSelected(views),
              views,
              policy,
              applied,
              Total.of(subtotal, shipping, applied.discountAmount())));
    }
    var views = shops.stream().flatMap(shop -> shop.items().stream()).toList();
    long selected = views.stream().filter(ItemView::selected).count();
    Total totals =
        Total.of(
            shops.stream().mapToLong(s -> s.totals().itemsAmount()).sum(),
            shops.stream().mapToLong(s -> s.totals().shippingAmount()).sum(),
            shops.stream().mapToLong(s -> s.totals().couponDiscount()).sum());
    return new CartView(
        views.size(),
        selected,
        allSelected(views),
        views.stream().filter(i -> i.availability() == Availability.OUT_OF_STOCK).count(),
        selected > 0,
        shops,
        totals);
  }

  private static Discount evaluate(Coupon coupon, long subtotal, LocalDateTime now) {
    BigDecimal amount = BigDecimal.valueOf(subtotal);
    boolean eligible = coupon.active() && "ISSUED".equalsIgnoreCase(coupon.issueStatus())
        && !now.isBefore(coupon.startsAt()) && now.isBefore(coupon.endsAt())
        && (coupon.expiredAt() == null || now.isBefore(coupon.expiredAt()))
        && !coupon.liveRestricted() && subtotal > 0 && amount.compareTo(coupon.minAmount()) >= 0;
    BigDecimal discount = eligible ? switch (coupon.discountType()) {
      case "FIXED" -> coupon.discountAmount();
      case "PERCENT" -> coupon.discountRate() == null ? null
          : amount.multiply(coupon.discountRate()).movePointLeft(2);
      default -> null;
    } : null;
    if (discount == null) {
      discount = BigDecimal.ZERO;
    }
    if (coupon.maxDiscount() != null) {
      discount = discount.min(coupon.maxDiscount());
    }
    long won = discount.max(BigDecimal.ZERO).min(amount).setScale(0, RoundingMode.DOWN).longValueExact();
    return new Discount(Long.toString(coupon.id()), coupon.name(), won);
  }

  private static ShippingPolicy shippingPolicy(Shop shop) {
    if (shop.baseFee() == null) {
      throw new ShippingPolicyUnavailable();
    }
    String type =
        shop.baseFee() == 0 ? "FREE" : shop.freeThreshold() == null ? "PAID" : "CONDITIONAL_FREE";
    return new ShippingPolicy(type, shop.baseFee(), shop.freeThreshold());
  }

  private static boolean allSelected(List<ItemView> views) {
    var selectable =
        views.stream().filter(i -> i.availability() == Availability.AVAILABLE).toList();
    return !selectable.isEmpty() && selectable.stream().allMatch(ItemView::selected);
  }

  private static long selectedSubtotal(List<ItemView> views) {
    return views.stream().filter(ItemView::selected).mapToLong(ItemView::lineAmount).sum();
  }

  private static List<ItemView> views(Shop shop, List<Item> items, Map<String, Product> products) {
    return items.stream()
        .filter(i -> i.shopUuid().equals(shop.uuid()))
        .map(i -> view(i, products.get(i.optionUuid()), shop.deliveryDescription()))
        .toList();
  }

  private static ItemView view(Item item, Product product, String delivery) {
    Availability availability = availability(product, item.quantity());
    long sale = product == null ? 0 : product.salePrice();
    return new ItemView(
        item.uuid(),
        item.productUuid(),
        item.optionUuid(),
        product == null ? "판매 정보 없음" : product.productName(),
        product == null ? null : product.optionLabel(),
        item.quantity(),
        item.selected() && availability == Availability.AVAILABLE,
        product == null ? null : product.representativeImageUrl(),
        availability,
        product == null ? 0 : product.regularPrice(),
        sale,
        sale * item.quantity(),
        delivery);
  }

  private static Availability availability(Product product, int quantity) {
    if (product == null || !product.selling()) {
      return Availability.NOT_FOR_SALE;
    }
    return product.stock() < quantity ? Availability.OUT_OF_STOCK : Availability.AVAILABLE;
  }

}

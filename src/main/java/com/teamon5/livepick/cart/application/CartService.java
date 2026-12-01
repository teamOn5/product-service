package com.teamon5.livepick.cart.application;

import com.teamon5.livepick.cart.domain.models.CartItem;
import com.teamon5.livepick.cart.domain.models.CartShop;
import com.teamon5.livepick.cart.domain.models.Quantity;
import com.teamon5.livepick.cart.infrastructure.CartStore;
import com.teamon5.livepick.cart.infrastructure.CartStore.Coupon;
import com.teamon5.livepick.cart.infrastructure.CartStore.Item;
import com.teamon5.livepick.cart.infrastructure.CartStore.Product;
import com.teamon5.livepick.cart.infrastructure.CartStore.Shop;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CartService {
  public enum Availability {
    AVAILABLE,
    OUT_OF_STOCK,
    NOT_FOR_SALE
  }

  public enum Scope {
    ITEM,
    SHOP,
    ALL
  }

  public enum Mode {
    MANUAL,
    AUTO,
    NONE
  }

  public static class CartError extends RuntimeException {
    public final int status;
    public final String code;

    public CartError(int status, String code, String message) {
      super(message);
      this.status = status;
      this.code = code;
    }
  }

  public record ItemView(
      String cartItemId,
      String productId,
      String optionCombinationId,
      String productName,
      String optionLabel,
      int quantity,
      boolean selected,
      String imageUrl,
      Availability availability,
      long regularUnitPrice,
      long saleUnitPrice,
      long lineAmount,
      String deliveryDescription) {}

  public record Total(
      long itemsAmount, long shippingAmount, long couponDiscount, long estimatedPayableAmount) {
    static Total of(long items, long shipping, long discount) {
      return new Total(items, shipping, discount, items + shipping - discount);
    }
  }

  public record ShippingPolicy(String type, long baseFee, Long freeShippingThreshold) {}

  public record CouponView(
      String userCouponId,
      String name,
      boolean eligible,
      long estimatedDiscount,
      String ineligibleReason) {}

  public record CouponList(
      int ownedCouponCount, String recommendedUserCouponId, List<CouponView> coupons) {}

  public record SelectedCoupon(
      Mode mode,
      int ownedCouponCount,
      String appliedUserCouponId,
      String appliedCouponName,
      long discountAmount) {}

  public record ShopView(
      String cartShopId,
      String shopId,
      String shopName,
      boolean selected,
      List<ItemView> items,
      ShippingPolicy shippingPolicy,
      SelectedCoupon coupon,
      Total totals) {}

  public record CartView(
      long itemCount,
      long selectedItemCount,
      boolean allSelected,
      long soldOutItemCount,
      boolean canCheckout,
      List<ShopView> shops,
      Total totals) {}

  public record AddResult(boolean created, ItemView item) {}

  public record OptionView(
      String optionCombinationId,
      String optionLabel,
      long saleUnitPrice,
      Availability availability) {}

  public record Options(String currentOptionCombinationId, List<OptionView> options) {}

  private final CartStore store;

  @Transactional(readOnly = true)
  public CartView get(String user) {
    List<Item> items = store.items(user);
    var products = products(items);
    var shops = new ArrayList<ShopView>();
    for (Shop shop : store.shops(user)) {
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
      CouponList coupons = couponList(user, shop, subtotal);
      Mode mode = Mode.valueOf(shop.couponMode());
      String chosenId =
          switch (mode) {
            case AUTO -> coupons.recommendedUserCouponId();
            case MANUAL -> Objects.toString(shop.couponId(), null);
            case NONE -> null;
          };
      CouponView chosen =
          coupons.coupons().stream()
              .filter(CouponView::eligible)
              .filter(c -> c.userCouponId().equals(chosenId))
              .findFirst()
              .orElse(null);
      SelectedCoupon applied =
          new SelectedCoupon(
              mode,
              coupons.ownedCouponCount(),
              chosen == null ? null : chosen.userCouponId(),
              chosen == null ? null : chosen.name(),
              chosen == null ? 0 : chosen.estimatedDiscount());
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

  @Transactional
  public AddResult add(String user, UUID option, int quantity) {
    store.lock(user);
    Product product = product(option);
    requirePurchasable(product, quantity);
    Shop shop =
        store.shops(user).stream()
            .filter(s -> s.shopId() == product.shopId())
            .findFirst()
            .orElse(null);
    if (shop == null) {
      store.addShop(UUID.randomUUID().toString(), user, product.shopId());
      shop =
          store.shops(user).stream()
              .filter(s -> s.shopId() == product.shopId())
              .findFirst()
              .orElseThrow();
    }
    CartShop domain = domain(user, shop, store.items(user));
    int before = domain.items().size();
    CartItem updated =
        domain.add(UUID.fromString(product.productUuid()), option, new Quantity(quantity));
    requirePurchasable(product, updated.quantity.value);
    Item saved = snapshot(shop.uuid(), updated);
    boolean created = domain.items().size() > before;
    if (created) {
      store.addItem(saved);
    } else {
      store.updateItem(saved);
    }
    return new AddResult(created, view(saved, product, shop.deliveryDescription()));
  }

  @Transactional
  public ItemView change(String user, UUID id, UUID option, Integer quantity) {
    if (option == null && quantity == null) {
      throw invalid("Provide quantity or an option");
    }
    store.lock(user);
    var items = store.items(user);
    Item current = ownedItem(items, id);
    Shop shop = ownedShop(user, UUID.fromString(current.shopUuid()));
    UUID nextOption = option == null ? UUID.fromString(current.optionUuid()) : option;
    Product product = product(nextOption);
    if (!product.productUuid().equals(current.productUuid()) || product.shopId() != shop.shopId()) {
      throw invalid("Choose another option of the same product");
    }
    int count = quantity == null ? current.quantity() : quantity;
    requirePurchasable(product, count);
    CartItem updated = domain(user, shop, items).change(id, nextOption, new Quantity(count));
    requirePurchasable(product, updated.quantity.value);
    Item saved = snapshot(shop.uuid(), updated);
    if (!updated.id.equals(id)) {
      store.delete(List.of(id.toString()));
    }
    store.updateItem(saved);
    return view(saved, product, shop.deliveryDescription());
  }

  @Transactional(readOnly = true)
  public Options options(String user, UUID id) {
    Item item = ownedItem(store.items(user), id);
    return new Options(
        item.optionUuid(),
        store.options(item.productUuid()).stream()
            .map(
                p ->
                    new OptionView(
                        p.optionUuid(),
                        p.optionLabel(),
                        p.salePrice(),
                        availability(p, item.quantity())))
            .toList());
  }

  @Transactional(readOnly = true)
  public void requireCheckoutItems(String user, List<UUID> ids) {
    var items = store.items(user);
    var products = products(items);
    for (UUID id : ids) {
      Item item = ownedItem(items, id);
      requirePurchasable(products.get(item.optionUuid()), item.quantity());
      if (!item.selected()) {
        throw invalid("Only selected items can be checked out");
      }
    }
  }

  @Transactional
  public void delete(String user, List<UUID> ids) {
    store.lock(user);
    var items = store.items(user);
    store.delete(ids.stream().map(id -> ownedItem(items, id).uuid()).distinct().toList());
  }

  @Transactional
  public void deleteSoldOut(String user) {
    store.lock(user);
    var items = store.items(user);
    var products = products(items);
    store.delete(
        items.stream()
            .filter(
                i ->
                    availability(products.get(i.optionUuid()), i.quantity())
                        == Availability.OUT_OF_STOCK)
            .map(Item::uuid)
            .toList());
  }

  @Transactional
  public CartView select(String user, Scope scope, boolean selected, List<UUID> ids, UUID shopId) {
    store.lock(user);
    var items = store.items(user);
    var products = products(items);
    List<Item> targets =
        switch (scope) {
          case ALL -> items;
          case SHOP -> {
            if (shopId == null) {
              throw invalid("cartShopId is required for SHOP");
            }
            String shopUuid = ownedShop(user, shopId).uuid();
            yield items.stream().filter(i -> i.shopUuid().equals(shopUuid)).toList();
          }
          case ITEM -> {
            if (ids == null || ids.isEmpty()) {
              throw invalid("itemIds is required for ITEM");
            }
            yield ids.stream().map(id -> ownedItem(items, id)).toList();
          }
        };
    if (selected && scope == Scope.ITEM) {
      targets.forEach(i -> requirePurchasable(products.get(i.optionUuid()), i.quantity()));
    }
    store.select(
        targets.stream()
            .filter(
                i ->
                    !selected
                        || availability(products.get(i.optionUuid()), i.quantity())
                            == Availability.AVAILABLE)
            .map(Item::uuid)
            .distinct()
            .toList(),
        selected);
    return get(user);
  }

  @Transactional(readOnly = true)
  public CouponList coupons(String user, UUID shopId) {
    Shop shop = ownedShop(user, shopId);
    var items = store.items(user);
    return couponList(user, shop, selectedSubtotal(views(shop, items, products(items))));
  }

  @Transactional
  public CartView selectCoupon(String user, UUID shopId, Mode mode, String couponId) {
    store.lock(user);
    Shop shop = ownedShop(user, shopId);
    Long picked = null;
    if (mode == Mode.MANUAL) {
      if (couponId == null || couponId.isBlank()) {
        throw invalid("userCouponId is required for MANUAL");
      }
      picked =
          coupons(user, shopId).coupons().stream()
              .filter(CouponView::eligible)
              .filter(c -> c.userCouponId().equals(couponId))
              .map(c -> Long.valueOf(c.userCouponId()))
              .findFirst()
              .orElseThrow(
                  () -> new CartError(409, "COUPON_NOT_APPLICABLE", "Coupon cannot be applied"));
    }
    store.setCoupon(shop.uuid(), mode.name(), picked);
    return get(user);
  }

  private CouponList couponList(String user, Shop shop, long subtotal) {
    LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
    var owned =
        store.coupons(user, shop.shopId()).stream().map(c -> evaluate(c, subtotal, now)).toList();
    String recommendation =
        owned.stream()
            .filter(CouponView::eligible)
            .max(Comparator.comparingLong(CouponView::estimatedDiscount))
            .map(CouponView::userCouponId)
            .orElse(null);
    return new CouponList(owned.size(), recommendation, owned);
  }

  static CouponView evaluate(Coupon coupon, long subtotal, LocalDateTime now) {
    String reason = null;
    BigDecimal amount = BigDecimal.valueOf(subtotal);
    if (!coupon.active()
        || !"ISSUED".equalsIgnoreCase(coupon.issueStatus())
        || now.isBefore(coupon.startsAt())
        || !now.isBefore(coupon.endsAt())
        || (coupon.expiredAt() != null && !now.isBefore(coupon.expiredAt()))) {
      reason = "UNAVAILABLE";
    } else if (coupon.liveRestricted()) {
      reason = "LIVE_CONTEXT_REQUIRED";
    } else if (subtotal == 0 || amount.compareTo(coupon.minAmount()) < 0) {
      reason = "MINIMUM_ORDER_AMOUNT";
    }
    BigDecimal discount =
        switch (coupon.discountType()) {
          case "FIXED" -> coupon.discountAmount();
          case "PERCENT" ->
              coupon.discountRate() == null
                  ? null
                  : amount.multiply(coupon.discountRate()).movePointLeft(2);
          default -> null;
        };
    if (reason == null && (discount == null || discount.signum() <= 0)) {
      reason = "UNAVAILABLE";
    }
    if (reason != null) {
      return new CouponView(Long.toString(coupon.id()), coupon.name(), false, 0, reason);
    }
    if (coupon.maxDiscount() != null) {
      discount = discount.min(coupon.maxDiscount());
    }
    long won =
        discount.max(BigDecimal.ZERO).min(amount).setScale(0, RoundingMode.DOWN).longValueExact();
    return new CouponView(
        Long.toString(coupon.id()), coupon.name(), won > 0, won, won > 0 ? null : "UNAVAILABLE");
  }

  private static ShippingPolicy shippingPolicy(Shop shop) {
    if (shop.baseFee() == null) {
      throw new CartError(503, "SHIPPING_POLICY_UNAVAILABLE", "Shipping policy is unavailable");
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

  private Map<String, Product> products(List<Item> items) {
    return store.products(items.stream().map(Item::optionUuid).distinct().toList());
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

  private static void requirePurchasable(Product product, int count) {
    Availability availability = availability(product, count);
    if (availability != Availability.AVAILABLE) {
      throw new CartError(409, availability.name(), "Requested option or quantity is unavailable");
    }
  }

  private static CartShop domain(String user, Shop shop, List<Item> items) {
    return CartShop.restore(
        UUID.fromString(shop.uuid()),
        UUID.fromString(user),
        UUID.fromString(shop.shopPublicId()),
        items.stream()
            .filter(i -> i.shopUuid().equals(shop.uuid()))
            .map(
                i ->
                    new CartItem(
                        UUID.fromString(i.uuid()),
                        UUID.fromString(i.productUuid()),
                        UUID.fromString(i.optionUuid()),
                        new Quantity(i.quantity()),
                        i.selected()))
            .toList());
  }

  private static Item snapshot(String shop, CartItem item) {
    return new Item(
        item.id.toString(),
        shop,
        item.productId.toString(),
        item.combinationId.toString(),
        item.quantity.value,
        item.selected);
  }

  private Product product(UUID option) {
    return store.product(option.toString()).orElseThrow(CartService::missing);
  }

  private Shop ownedShop(String user, UUID id) {
    return store.shops(user).stream()
        .filter(s -> s.uuid().equals(id.toString()))
        .findFirst()
        .orElseThrow(CartService::missing);
  }

  private static Item ownedItem(List<Item> items, UUID id) {
    return items.stream()
        .filter(i -> i.uuid().equals(id.toString()))
        .findFirst()
        .orElseThrow(CartService::missing);
  }

  private static CartError missing() {
    return new CartError(404, "RESOURCE_NOT_FOUND", "Cart resource or product option not found");
  }

  private static CartError invalid(String message) {
    return new CartError(400, "INVALID_REQUEST", message);
  }
}

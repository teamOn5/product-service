package com.teamon5.livepick.cart.application;

import static com.teamon5.livepick.cart.domain.models.CartProduct.Availability.AVAILABLE;
import static com.teamon5.livepick.cart.domain.models.CartProduct.Availability.NOT_FOR_SALE;
import static com.teamon5.livepick.cart.domain.models.CartProduct.Availability.SOLD_OUT;

import com.teamon5.livepick.cart.application.CartResponse.Coupon;
import com.teamon5.livepick.cart.application.CartResponse.CouponOption;
import com.teamon5.livepick.cart.application.CartResponse.Coupons;
import com.teamon5.livepick.cart.application.CartResponse.Item;
import com.teamon5.livepick.cart.application.CartResponse.Option;
import com.teamon5.livepick.cart.application.CartResponse.Options;
import com.teamon5.livepick.cart.application.CartResponse.Shop;
import com.teamon5.livepick.cart.application.CartResponse.Totals;
import com.teamon5.livepick.cart.domain.CartFailure;
import com.teamon5.livepick.cart.domain.CartFailure.Code;
import com.teamon5.livepick.cart.domain.models.CartItem;
import com.teamon5.livepick.cart.domain.models.CartProduct;
import com.teamon5.livepick.cart.domain.models.CartProduct.Availability;
import com.teamon5.livepick.cart.domain.models.CartShop;
import com.teamon5.livepick.cart.domain.models.CartShop.CouponMode;
import com.teamon5.livepick.cart.infrastructure.CartCouponClient;
import com.teamon5.livepick.cart.infrastructure.CartItemRepository;
import com.teamon5.livepick.cart.infrastructure.CartProductRepository;
import com.teamon5.livepick.cart.infrastructure.CartShippingPolicies;
import com.teamon5.livepick.cart.infrastructure.CartShopRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class CartService {

  private final CartShopRepository shops;
  private final CartItemRepository items;
  private final CartProductRepository products;
  private final CartShippingPolicies shipping;
  private final CartCouponClient coupons;

  public enum Scope { ITEM, SHOP, ALL }

  public record Added(Item item, boolean created) {}

  @Transactional(readOnly = true)
  public CartResponse getCart(UUID user, String authorization) {
    var userShops = shops.findByUserIdOrderById(user);
    return view(userShops, loadItems(userShops), authorization);
  }

  public Added addItem(UUID user, UUID optionId, int quantity) {
    var product = findOption(optionId);
    shops.ensureShop(UUID.randomUUID().toString(), user.toString(), product.shopId().toString());
    var shop = shops.lockShop(user, product.shopId());
    product = findOption(optionId);
    var existing = loadItems(List.of(shop)).stream()
        .filter(row -> row.getOptionId().equals(optionId)).findFirst();
    if (existing.isPresent()) {
      var item = existing.get();
      int updated = checkedQuantity(product, (long) item.getQuantity() + quantity);
      item.change(optionId, updated);
      return new Added(toItem(item, product), false);
    }
    checkedQuantity(product, quantity);
    var item = items.save(CartItem.create(shop, product.productId(), optionId, quantity));
    return new Added(toItem(item, product), true);
  }

  public Item updateItem(UUID user, UUID id, Integer quantity, UUID optionId) {
    var all = loadItems(shops.lockShops(user));
    var item = findItem(all, id);
    UUID target = optionId == null ? item.getOptionId() : optionId;
    var product = findOption(target);
    if (!item.getProductId().equals(product.productId())) {
      throw new CartFailure(Code.INVALID_REQUEST);
    }
    int requested = quantity == null ? item.getQuantity() : quantity;
    var duplicate = all.stream()
        .filter(row -> !row.getUuid().equals(id) && row.getOptionId().equals(target))
        .findFirst();
    if (duplicate.isPresent()) {
      var retained = duplicate.get();
      int updated = checkedQuantity(product, (long) retained.getQuantity() + requested);
      retained.change(target, updated);
      retained.select(retained.isSelected() || item.isSelected());
      items.delete(item);
      return toItem(retained, product);
    }
    item.change(target, checkedQuantity(product, requested));
    return toItem(item, product);
  }

  @Transactional(readOnly = true)
  public Options getOptions(UUID user, UUID id) {
    var item = findItem(loadItems(shops.findByUserIdOrderById(user)), id);
    return new Options(item.getOptionId(), products.findProductOptions(item.getProductId()).stream()
        .map(option -> new Option(option.optionId(), option.optionLabel(), option.saleUnitPrice(),
            option.availability(item.getQuantity()))).toList());
  }

  public CartResponse select(UUID user, Scope scope, boolean selected, List<UUID> itemIds,
      UUID shopId, String authorization) {
    var userShops = shops.lockShops(user);
    var all = loadItems(userShops);
    var catalog = catalog(all);
    List<CartItem> targets = switch (scope) {
      case ITEM -> matchingItems(all, itemIds);
      case SHOP -> {
        var shop = findShop(userShops, shopId);
        yield itemsOfShop(all, shop);
      }
      case ALL -> all;
    };
    for (var item : targets) {
      var availability = availability(item, catalog.get(item.getOptionId()));
      if (selected && availability != AVAILABLE && scope == Scope.ITEM) {
        throw unavailable(availability);
      }
      item.select(selected && availability == AVAILABLE);
    }
    return view(userShops, all, catalog, authorization);
  }

  public void deleteItems(UUID user, List<UUID> ids) {
    var userShops = shops.lockShops(user);
    var all = loadItems(userShops);
    delete(userShops, all, matchingItems(all, ids));
  }

  public void deleteSoldOut(UUID user) {
    var userShops = shops.lockShops(user);
    var all = loadItems(userShops);
    var catalog = catalog(all);
    delete(userShops, all, all.stream()
        .filter(item -> soldOut(catalog.get(item.getOptionId()))).toList());
  }

  @Transactional(readOnly = true)
  public Coupons getCoupons(UUID user, UUID shopUuid, String authorization) {
    var userShops = shops.findByUserIdOrderById(user);
    var shop = findShop(userShops, shopUuid);
    var shopItems = itemsOfShop(loadItems(userShops), shop);
    return fetchCoupons(shop, viewItems(shopItems, catalog(shopItems)), authorization);
  }

  public CartResponse chooseCoupon(UUID user, UUID shopUuid, CouponMode mode, UUID couponId,
      String authorization) {
    var userShops = shops.lockShops(user);
    var shop = findShop(userShops, shopUuid);
    var all = loadItems(userShops);
    var catalog = catalog(all);
    if (mode != CouponMode.NONE) {
      var choices = fetchCoupons(shop, viewItems(itemsOfShop(all, shop), catalog), authorization);
      if (mode == CouponMode.MANUAL && applicableCoupon(choices, couponId) == null) {
        throw new CartFailure(Code.COUPON_NOT_APPLICABLE);
      }
      shop.chooseCoupon(mode, couponId);
      return view(userShops, all, catalog, authorization, Map.of(shop.getId(), choices));
    }
    shop.chooseCoupon(mode, null);
    return view(userShops, all, catalog, authorization);
  }

  private void delete(List<CartShop> userShops, List<CartItem> all, List<CartItem> removed) {
    items.deleteAll(removed);
    var removedIds = removed.stream().map(CartItem::getUuid).collect(Collectors.toSet());
    var retained = all.stream().filter(item -> !removedIds.contains(item.getUuid()))
        .map(item -> item.getShop().getId()).collect(Collectors.toSet());
    userShops.stream().filter(shop -> !retained.contains(shop.getId()))
        .forEach(shop -> shop.chooseCoupon(CouponMode.NONE, null));
  }

  private CartResponse view(List<CartShop> userShops, List<CartItem> rows, String authorization) {
    return view(userShops, rows, catalog(rows), authorization);
  }

  private CartResponse view(List<CartShop> userShops, List<CartItem> rows,
      Map<UUID, CartProduct> productByOption, String authorization) {
    return view(userShops, rows, productByOption, authorization, Map.of());
  }

  private CartResponse view(List<CartShop> userShops, List<CartItem> rows,
      Map<UUID, CartProduct> productByOption, String authorization, Map<Long, Coupons> known) {
    var grouped = rows.stream().collect(Collectors.groupingBy(item -> item.getShop().getId()));
    List<Shop> results = new ArrayList<>();
    for (var shop : userShops) {
      var shopRows = grouped.get(shop.getId());
      if (shopRows != null) {
        results.add(viewShop(
            shop, shopRows, productByOption, authorization, known.get(shop.getId())));
      }
    }
    var visible = results.stream().flatMap(shop -> shop.items().stream()).toList();
    int available = (int) visible.stream().filter(item -> item.availability() == AVAILABLE).count();
    int selected = (int) visible.stream().filter(Item::selected).count();
    int soldOut = (int) rows.stream()
        .filter(item -> soldOut(productByOption.get(item.getOptionId()))).count();
    long subtotal = results.stream().mapToLong(shop -> shop.totals().itemsAmount()).sum();
    long discounts = results.stream().mapToLong(shop -> shop.totals().couponDiscount()).sum();
    Long shippingFee = results.stream().anyMatch(shop -> shop.totals().shippingAmount() == null)
        ? null : results.stream().mapToLong(shop -> shop.totals().shippingAmount()).sum();
    return new CartResponse(visible.size(), selected, available > 0 && selected == available,
        soldOut, selected > 0, List.copyOf(results), Totals.of(subtotal, shippingFee, discounts));
  }

  private Shop viewShop(CartShop shop, List<CartItem> rows, Map<UUID, CartProduct> catalog,
      String authorization, Coupons known) {
    var lines = viewItems(rows, catalog);
    long subtotal = subtotal(lines);
    boolean hasSelectedItems = lines.stream().anyMatch(Item::selected);
    var policy = shipping.forShop(shop.getShopId());
    var choices = known;
    if (choices == null && coupons.isConfigured() && authorization != null) {
      choices = fetchCoupons(shop, lines, authorization);
    }
    CouponOption applied = null;
    if (choices != null && shop.getCouponMode() != CouponMode.NONE) {
      applied = applicableCoupon(choices, shop.getCouponMode() == CouponMode.AUTO
          ? choices.recommendedUserCouponId() : shop.getUserCouponId());
    }
    long discount = applied == null ? 0 : applied.estimatedDiscount();
    Integer ownedCount = choices == null ? null : choices.ownedCouponCount();
    var coupon = new Coupon(shop.getCouponMode(), ownedCount,
        applied == null ? null : applied.userCouponId(), applied == null ? null : applied.name(),
        discount);
    var name = rows.stream().map(item -> catalog.get(item.getOptionId()))
        .filter(product -> product != null && product.shopName() != null)
        .map(CartProduct::shopName).findFirst().orElse(null);
    boolean selected = hasSelectedItems && lines.stream()
        .filter(item -> item.availability() == AVAILABLE).allMatch(Item::selected);
    return new Shop(shop.getUuid(), shop.getShopId(), name, selected, lines, policy, coupon,
        Totals.of(subtotal, policy.fee(subtotal, hasSelectedItems), discount));
  }

  private Coupons fetchCoupons(CartShop shop, List<Item> lines, String authorization) {
    return coupons.getCoupons(authorization, shop.getShopId(), subtotal(lines),
        lines.stream().anyMatch(Item::selected));
  }

  private static CouponOption applicableCoupon(Coupons choices, UUID id) {
    return choices.coupons().stream()
        .filter(coupon -> coupon.eligible() && coupon.userCouponId().equals(id))
        .findFirst().orElse(null);
  }

  private static long subtotal(List<Item> lines) {
    return lines.stream().filter(Item::selected).mapToLong(Item::lineAmount).sum();
  }

  private static List<Item> viewItems(List<CartItem> rows, Map<UUID, CartProduct> catalog) {
    return rows.stream().map(item -> toItem(item, catalog.get(item.getOptionId()))).toList();
  }

  private static Item toItem(CartItem item, CartProduct product) {
    var available = availability(item, product);
    return new Item(item.getUuid(), item.getProductId(), item.getOptionId(),
        product == null ? null : product.productName(),
        product == null ? null : product.optionLabel(),
        item.getQuantity(), item.isSelected() && available == AVAILABLE,
        product == null ? null : product.imageUrl(), available,
        product == null ? null : product.regularUnitPrice(),
        product == null ? null : product.saleUnitPrice(),
        product == null ? null : product.saleUnitPrice() * item.getQuantity(), null);
  }

  private static boolean soldOut(CartProduct product) {
    return product != null && product.forSale() && product.stock() == 0;
  }

  private static Availability availability(CartItem item, CartProduct product) {
    return product == null ? NOT_FOR_SALE : product.availability(item.getQuantity());
  }

  private CartProduct findOption(UUID optionId) {
    return products.findOption(optionId)
        .orElseThrow(() -> new CartFailure(Code.RESOURCE_NOT_FOUND));
  }

  private Map<UUID, CartProduct> catalog(List<CartItem> rows) {
    if (rows.isEmpty()) {
      return Map.of();
    }
    var ids = rows.stream().map(CartItem::getOptionId).collect(Collectors.toSet());
    return products.findOptions(ids).stream()
        .collect(Collectors.toMap(CartProduct::optionId, Function.identity()));
  }

  private List<CartItem> loadItems(Collection<CartShop> scope) {
    return scope.isEmpty() ? List.of() : items.findByShopInOrderById(scope);
  }

  private static List<CartItem> itemsOfShop(List<CartItem> all, CartShop shop) {
    return all.stream().filter(item -> item.getShop().getId().equals(shop.getId())).toList();
  }

  private static CartItem findItem(List<CartItem> all, UUID id) {
    return all.stream().filter(item -> item.getUuid().equals(id)).findFirst()
        .orElseThrow(() -> new CartFailure(Code.RESOURCE_NOT_FOUND));
  }

  private static CartShop findShop(List<CartShop> scope, UUID id) {
    return scope.stream().filter(shop -> shop.getUuid().equals(id)).findFirst()
        .orElseThrow(() -> new CartFailure(Code.RESOURCE_NOT_FOUND));
  }

  private static List<CartItem> matchingItems(List<CartItem> all, List<UUID> ids) {
    var unique = java.util.Set.copyOf(ids);
    var matched = all.stream().filter(item -> unique.contains(item.getUuid())).toList();
    if (matched.size() != unique.size()) {
      throw new CartFailure(Code.RESOURCE_NOT_FOUND);
    }
    return matched;
  }

  private static int checkedQuantity(CartProduct product, long quantity) {
    if (quantity > Integer.MAX_VALUE) {
      throw new CartFailure(Code.OUT_OF_STOCK);
    }
    var status = product.availability((int) quantity);
    if (status != AVAILABLE) {
      throw unavailable(status);
    }
    return (int) quantity;
  }

  private static CartFailure unavailable(Availability status) {
    return new CartFailure(status == SOLD_OUT ? Code.OUT_OF_STOCK : Code.NOT_FOR_SALE);
  }
}

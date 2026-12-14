package com.teamon5.livepick.cart.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamon5.livepick.cart.domain.models.CartItem;
import com.teamon5.livepick.cart.domain.models.CartProduct;
import com.teamon5.livepick.cart.domain.models.CartShop;
import com.teamon5.livepick.cart.infrastructure.CartCouponClient;
import com.teamon5.livepick.cart.infrastructure.CartItemRepository;
import com.teamon5.livepick.cart.infrastructure.CartProductRepository;
import com.teamon5.livepick.cart.infrastructure.CartShippingPolicies;
import com.teamon5.livepick.cart.infrastructure.CartShopRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CartServiceTest {

  @Test
  void 실제로_재고가_소진된_판매옵션만_삭제한다() {
    var shops = mock(CartShopRepository.class);
    var items = mock(CartItemRepository.class);
    var products = mock(CartProductRepository.class);
    var service = new CartService(shops, items, products, mock(CartShippingPolicies.class),
        mock(CartCouponClient.class));
    var owner = UUID.randomUUID();
    var shop = mock(CartShop.class);
    when(shop.getId()).thenReturn(1L);
    var shopId = UUID.randomUUID();
    var productId = UUID.randomUUID();
    var empty = item(shop, productId);
    var insufficient = item(shop, productId);
    var inactive = item(shop, productId);
    var scope = List.of(shop);
    when(shops.lockShops(owner)).thenReturn(scope);
    when(items.findByShopInOrderById(scope)).thenReturn(List.of(empty, insufficient, inactive));
    when(products.findOptions(Set.of(
        empty.getOptionId(), insufficient.getOptionId(), inactive.getOptionId())))
        .thenReturn(List.of(
            option(empty, shopId, 0, true),
            option(insufficient, shopId, 1, true),
            option(inactive, shopId, 0, false)));

    service.deleteSoldOut(owner);

    verify(items).deleteAll(List.of(empty));
  }

  private static CartItem item(CartShop shop, UUID productId) {
    return CartItem.create(shop, productId, UUID.randomUUID(), 2);
  }

  private static CartProduct option(CartItem item, UUID shopId, int stock, boolean forSale) {
    return new CartProduct(item.getOptionId(), item.getProductId(), shopId, "상품", "스토어",
        "옵션", null, 1500, 1000, stock, forSale);
  }
}

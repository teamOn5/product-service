package com.teamon5.livepick.cart.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamon5.livepick.cart.application.CartService.CartError;
import com.teamon5.livepick.cart.infrastructure.CartStore;
import com.teamon5.livepick.cart.infrastructure.CartStore.Coupon;
import com.teamon5.livepick.cart.infrastructure.CartStore.Item;
import com.teamon5.livepick.cart.infrastructure.CartStore.Product;
import com.teamon5.livepick.cart.infrastructure.CartStore.Shop;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CartServiceTest {
  private final CartStore store = mock(CartStore.class);
  private final CartService service = new CartService(store);
  private final String user = UUID.randomUUID().toString();
  private final String shop = UUID.randomUUID().toString();
  private final String product = UUID.randomUUID().toString();
  private final UUID option = UUID.randomUUID();
  private final Item existing =
      new Item(UUID.randomUUID().toString(), shop, product, option.toString(), 1, true);

  @Test
  void 같은_옵션을_다시_담으면_행_ID를_유지하고_수량을_합산한다() {
    when(store.items(user)).thenReturn(List.of(existing));
    when(store.shops(user))
        .thenReturn(
            List.of(
                new Shop(
                    shop, 1, UUID.randomUUID().toString(), "store", null, "NONE", 0L, null, null)));
    when(store.product(option.toString()))
        .thenReturn(
            Optional.of(
                new Product(
                    option.toString(), "M", product, "셔츠", 1, null, 12000, 10000, 4, true)));

    var result = service.add(user, option, 2);

    assertThat(result.created()).isFalse();
    assertThat(result.item().cartItemId()).isEqualTo(existing.uuid());
    assertThat(result.item().quantity()).isEqualTo(3);
    verify(store).updateItem(new Item(existing.uuid(), shop, product, option.toString(), 3, true));
  }

  @Test
  void 다른_회원의_상품이_포함된_삭제는_거절한다() {
    when(store.items(user)).thenReturn(List.of(existing));

    assertThatThrownBy(
            () ->
                service.delete(user, List.of(UUID.fromString(existing.uuid()), UUID.randomUUID())))
        .isInstanceOfSatisfying(CartError.class, error -> assertThat(error.status).isEqualTo(404));
    verify(store, org.mockito.Mockito.never()).delete(org.mockito.ArgumentMatchers.anyList());
  }

  @Test
  void 정률_쿠폰의_최대_할인과_만료를_적용한다() {
    var now = LocalDateTime.of(2026, 12, 1, 0, 0);
    var coupon =
        new Coupon(
            1,
            "할인",
            "PERCENT",
            null,
            BigDecimal.TEN,
            BigDecimal.valueOf(1500),
            BigDecimal.valueOf(10000),
            true,
            "ISSUED",
            now.minusDays(1),
            now.plusDays(1),
            null,
            false);

    assertThat(CartService.evaluate(coupon, 18900, now).estimatedDiscount()).isEqualTo(1500);
    assertThat(CartService.evaluate(coupon, 18900, now.plusDays(1)).eligible()).isFalse();
  }
}

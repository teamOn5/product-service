package com.teamon5.livepick.cart.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamon5.livepick.cart.domain.CartReadModel.Item;
import com.teamon5.livepick.cart.domain.CartReadModel.Product;
import com.teamon5.livepick.cart.domain.CartReadModel.Shop;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CartReadModelTest {
  private final LocalDateTime now = LocalDateTime.of(2026, 12, 1, 0, 0);

  @Test
  void 빈_장바구니는_빈_목록과_0원을_반환한다() {
    var result = CartReadModel.assemble(List.of(), Map.of(), List.of(), Map.of(), now);
    assertThat(result.shops()).isEmpty();
    assertThat(result.canCheckout()).isFalse();
    assertThat(result.totals().estimatedPayableAmount()).isZero();
  }

  @Test
  void 선택된_판매가능_상품만_합계에_포함한다() {
    var shop = new Shop("cart", 1, "store", "판매점", null, "NONE", 3000L, 50000L, null);
    var available = new Product("buy", "M", "item", "셔츠", 1, null, 12000, 10000, 4, true);
    var soldOut = new Product("sold", "L", "item", "셔츠", 1, null, 12000, 10000, 0, true);
    var items = List.of(new Item("a", "cart", "item", "buy", 2, true),
        new Item("b", "cart", "item", "sold", 1, true));
    var result = CartReadModel.assemble(
        items, Map.of("buy", available, "sold", soldOut), List.of(shop), Map.of(), now);

    assertThat(result.itemCount()).isEqualTo(2);
    assertThat(result.selectedItemCount()).isEqualTo(1);
    assertThat(result.soldOutItemCount()).isEqualTo(1);
    assertThat(result.totals().estimatedPayableAmount()).isEqualTo(23000);
  }
}

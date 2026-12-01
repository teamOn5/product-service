package com.teamon5.livepick.cart.application;

import com.teamon5.livepick.cart.domain.CartReadModel;
import com.teamon5.livepick.cart.domain.CartReadModel.CartView;
import com.teamon5.livepick.cart.domain.CartReadModel.Coupon;
import com.teamon5.livepick.cart.domain.CartReadModel.Item;
import com.teamon5.livepick.cart.infrastructure.CartQueryStore;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CartQueryService {
  private final CartQueryStore store;

  @Transactional(readOnly = true)
  public CartView get(String memberId) {
    var items = store.items(memberId);
    Set<String> cartIds = items.stream().map(Item::shopUuid).collect(Collectors.toSet());
    var shops = store.shops(memberId).stream().filter(shop -> cartIds.contains(shop.uuid())).toList();
    var coupons = new HashMap<Long, List<Coupon>>();
    shops.forEach(shop -> coupons.put(shop.shopId(), store.coupons(memberId, shop.shopId())));
    var products = store.products(items.stream().map(Item::optionUuid).distinct().toList());
    return CartReadModel.assemble(items, products, shops, coupons, LocalDateTime.now(ZoneOffset.UTC));
  }
}

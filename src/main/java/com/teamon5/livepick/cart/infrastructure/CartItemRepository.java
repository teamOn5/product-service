package com.teamon5.livepick.cart.infrastructure;

import com.teamon5.livepick.cart.domain.models.CartItem;
import com.teamon5.livepick.cart.domain.models.CartShop;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

  List<CartItem> findByShopInOrderById(Collection<CartShop> shops);
}

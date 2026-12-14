package com.teamon5.livepick.cart.infrastructure;

import com.teamon5.livepick.cart.domain.models.CartShop;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CartShopRepository extends JpaRepository<CartShop, Long> {

  @Modifying
  @Query(value = """
      INSERT INTO cart_shop (cart_shop_uuid, user_id, shop_id, coupon_mode)
      VALUES (:uuid, :userId, :shopId, 'NONE')
      ON DUPLICATE KEY UPDATE cart_shop_id = cart_shop_id
      """, nativeQuery = true)
  void ensureShop(String uuid, String userId, String shopId);

  List<CartShop> findByUserIdOrderById(UUID userId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from CartShop s where s.userId = :userId and s.shopId = :shopId")
  CartShop lockShop(UUID userId, UUID shopId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from CartShop s where s.userId = :userId order by s.id")
  List<CartShop> lockShops(UUID userId);
}

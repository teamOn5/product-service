package com.teamon5.livepick.cart.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "cart_shop", uniqueConstraints = {
    @UniqueConstraint(name = "uk_cart_shop_uuid", columnNames = "cart_shop_uuid"),
    @UniqueConstraint(name = "uk_cart_member_shop", columnNames = {"user_id", "shop_id"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CartShop {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "cart_shop_id")
  private Long id;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "cart_shop_uuid", nullable = false, length = 36)
  private UUID uuid;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "user_id", nullable = false, length = 36)
  private UUID userId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "shop_id", nullable = false, length = 36)
  private UUID shopId;

  @Enumerated(EnumType.STRING)
  @Column(name = "coupon_mode", nullable = false, length = 8)
  private CouponMode couponMode;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "user_coupon_id", length = 36)
  private UUID userCouponId;

  public enum CouponMode { MANUAL, AUTO, NONE }

  public void chooseCoupon(CouponMode mode, UUID couponId) {
    couponMode = mode;
    userCouponId = couponId;
  }
}

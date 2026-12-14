package com.teamon5.livepick.cart.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "cart_items", uniqueConstraints = {
    @UniqueConstraint(name = "uk_cart_item_uuid", columnNames = "cart_item_uuid"),
    @UniqueConstraint(name = "uk_cart_shop_option",
        columnNames = {"cart_shop_id", "option_combination_id"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CartItem {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "cart_item_id")
  private Long id;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "cart_item_uuid", nullable = false, length = 36)
  private UUID uuid;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "cart_shop_id", nullable = false)
  private CartShop shop;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "product_id", nullable = false, length = 36)
  private UUID productId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "option_combination_id", nullable = false, length = 36)
  private UUID optionId;

  @Column(name = "quantity", nullable = false)
  private int quantity;

  @Column(name = "is_selected", nullable = false)
  private boolean selected;

  public static CartItem create(CartShop shop, UUID productId, UUID optionId, int quantity) {
    var item = new CartItem();
    item.uuid = UUID.randomUUID();
    item.shop = shop;
    item.productId = productId;
    item.optionId = optionId;
    item.quantity = quantity;
    item.selected = true;
    return item;
  }

  public void change(UUID optionId, int quantity) {
    this.optionId = optionId;
    this.quantity = quantity;
  }

  public void select(boolean selected) {
    this.selected = selected;
  }
}

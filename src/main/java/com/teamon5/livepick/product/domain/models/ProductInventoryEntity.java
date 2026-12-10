package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(
    name = "product_inventory",
    uniqueConstraints = @UniqueConstraint(name = "UK_PRODUCT_INVENTORY_COMBINATION", columnNames = "option_combination_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductInventoryEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "inventory_id", nullable = false)
  private Long inventoryId;

  @Column(name = "option_combination_id", nullable = false)
  private long optionCombinationId;

  @ColumnDefault("0")
  @Column(name = "stock_quantity", nullable = false)
  private int stockQuantity;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime updatedAt;

  public static ProductInventoryEntity create(long optionId, int quantity) {
    var inventory = new ProductInventoryEntity();
    inventory.optionCombinationId = optionId;
    inventory.stockQuantity = quantity;
    return inventory;
  }

  public void changeStock(int quantity) {
    stockQuantity = quantity;
  }
}

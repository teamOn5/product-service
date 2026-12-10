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
    name = "product_inventory_alert_setting",
    uniqueConstraints = @UniqueConstraint(name = "UK_PRODUCT_INVENTORY_ALERT_COMBINATION", columnNames = "option_combination_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductInventoryAlertSettingEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "inventory_alert_setting_id", nullable = false)
  private Long inventoryAlertSettingId;

  @Column(name = "option_combination_id", nullable = false)
  private long optionCombinationId;

  @ColumnDefault("0")
  @Column(name = "threshold_quantity", nullable = false)
  private int thresholdQuantity;

  @ColumnDefault("1")
  @Column(name = "is_enabled", nullable = false, columnDefinition = "TINYINT(1)")
  private boolean isEnabled = true;

  @Column(name = "last_alerted_at", columnDefinition = "DATETIME")
  private LocalDateTime lastAlertedAt;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime updatedAt;
}

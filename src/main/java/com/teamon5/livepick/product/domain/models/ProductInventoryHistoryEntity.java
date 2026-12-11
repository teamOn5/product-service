package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
    name = "product_inventory_history",
    indexes = @Index(name = "IDX_PRODUCT_INVENTORY_HISTORY_COMBINATION", columnList = "option_combination_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductInventoryHistoryEntity {

  public static ProductInventoryHistoryEntity adjustment(
      long optionId, int before, int after, UUID actor) {
    var entry = new ProductInventoryHistoryEntity();
    entry.optionCombinationId = optionId;
    entry.movementType = "ADJUSTMENT";
    entry.quantityChange = after - before;
    entry.quantityAfter = after;
    entry.createdBy = actor;
    return entry;
  }

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "request_uuid", length = 36, unique = true)
  private UUID requestUuid;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "reference_uuid", length = 36)
  private UUID referenceUuid;

  public static ProductInventoryHistoryEntity movement(
      long optionId, int before, int after, UUID request, UUID reference, String type) {
    var entry = adjustment(optionId, before, after, null);
    entry.movementType = type;
    entry.requestUuid = request;
    entry.referenceUuid = reference;
    return entry;
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "inventory_history_id", nullable = false)
  private Long inventoryHistoryId;

  @Column(name = "option_combination_id", nullable = false)
  private long optionCombinationId;

  @Column(name = "movement_type", nullable = false, length = 30)
  private String movementType;

  @Column(name = "quantity_change", nullable = false)
  private int quantityChange;

  @Column(name = "quantity_after", nullable = false)
  private int quantityAfter;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "related_event_uuid", length = 36)
  private UUID relatedEventUuid;

  @Column(name = "reason", length = 500)
  private String reason;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "created_by", length = 36)
  private UUID createdBy;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @CreationTimestamp
  @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime createdAt;
}

package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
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
    name = "product_outbox",
    uniqueConstraints = @UniqueConstraint(name = "UK_PRODUCT_OUTBOX_EVENT_UUID", columnNames = "event_uuid"),
    indexes = @Index(name = "IDX_PRODUCT_OUTBOX_STATUS", columnList = "event_status, created_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductOutboxEntity {

  public static ProductOutboxEntity inventoryRejection(UUID eventId, long orderId, String payload) {
    var event = new ProductOutboxEntity();
    event.eventUuid = eventId;
    event.aggregateType = "ORDER_INVENTORY";
    event.aggregateId = orderId;
    event.eventType = "InventoryConfirmationRejected";
    event.payload = payload;
    return event;
  }

  public void published() {
    eventStatus = "PUBLISHED";
    publishedAt = LocalDateTime.now();
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "outbox_id", nullable = false)
  private Long outboxId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "event_uuid", nullable = false, length = 36)
  private UUID eventUuid;

  @Column(name = "aggregate_type", nullable = false, length = 100)
  private String aggregateType;

  @Column(name = "aggregate_id", nullable = false)
  private long aggregateId;

  @Column(name = "event_type", nullable = false, length = 100)
  private String eventType;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "payload", nullable = false, columnDefinition = "JSON")
  private String payload;

  @ColumnDefault("'PENDING'")
  @Column(name = "event_status", nullable = false, length = 30)
  private String eventStatus = "PENDING";

  @ColumnDefault("CURRENT_TIMESTAMP")
  @CreationTimestamp
  @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime createdAt;

  @Column(name = "published_at", columnDefinition = "DATETIME")
  private LocalDateTime publishedAt;

  @ColumnDefault("0")
  @Column(name = "retry_count", nullable = false)
  private int retryCount;

  @Column(name = "last_error", length = 1000)
  private String lastError;
}

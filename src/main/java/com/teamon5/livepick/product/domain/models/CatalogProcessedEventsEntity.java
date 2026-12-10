package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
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
@Table(name = "catalog_processed_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CatalogProcessedEventsEntity {

  @Id
  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "event_id", nullable = false, length = 36)
  private UUID eventId;

  @Column(name = "event_type", nullable = false, length = 100)
  private String eventType;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @CreationTimestamp
  @Column(name = "processed_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime processedAt;
}

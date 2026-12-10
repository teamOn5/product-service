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
    name = "product_bulk_job_result",
    indexes = @Index(name = "IDX_PRODUCT_BULK_JOB_RESULT_JOB", columnList = "bulk_job_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductBulkJobResultEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "bulk_job_result_id", nullable = false)
  private Long bulkJobResultId;

  @Column(name = "bulk_job_id", nullable = false)
  private long bulkJobId;

  @Column(name = "row_number", nullable = false)
  private int rowNumber;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "product_uuid", length = 36)
  private UUID productUuid;

  @Column(name = "result_status", nullable = false, length = 32)
  private String resultStatus;

  @Column(name = "error_message", length = 1000)
  private String errorMessage;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @CreationTimestamp
  @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime createdAt;
}

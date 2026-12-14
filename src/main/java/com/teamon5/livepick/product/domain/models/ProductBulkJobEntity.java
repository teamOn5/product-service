package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
    name = "product_bulk_job",
    uniqueConstraints = @UniqueConstraint(name = "UK_PRODUCT_BULK_JOB_UUID", columnNames = "bulk_job_uuid"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductBulkJobEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "bulk_job_id", nullable = false)
  private Long bulkJobId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "bulk_job_uuid", nullable = false, length = 36)
  private UUID bulkJobUuid;

  @Column(name = "job_type", nullable = false, length = 32)
  private String jobType;

  @ColumnDefault("'PENDING'")
  @Column(name = "job_status", nullable = false, length = 32)
  private String jobStatus = "PENDING";

  @ColumnDefault("0")
  @Column(name = "total_count", nullable = false)
  private int totalCount;

  @ColumnDefault("0")
  @Column(name = "success_count", nullable = false)
  private int successCount;

  @ColumnDefault("0")
  @Column(name = "failure_count", nullable = false)
  private int failureCount;

  @Column(name = "file_name", length = 255)
  private String fileName;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "created_by", nullable = false, length = 36)
  private UUID createdBy;

  @Column(name = "started_at", columnDefinition = "DATETIME")
  private LocalDateTime startedAt;

  @Column(name = "completed_at", columnDefinition = "DATETIME")
  private LocalDateTime completedAt;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @CreationTimestamp
  @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime createdAt;
}

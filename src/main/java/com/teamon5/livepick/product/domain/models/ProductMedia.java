package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "product_media")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductMedia {

  @Id
  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(length = 36)
  private UUID id;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(nullable = false, length = 36)
  private UUID shopUuid;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(nullable = false, length = 36)
  private UUID accountId;

  @Column(nullable = false, length = 255)
  private String originalFileName;

  @Column(nullable = false, length = 32)
  private String contentType;

  @Column(nullable = false)
  private long fileSize;

  @Column(nullable = false, length = 160)
  private String objectKey;

  @Column(nullable = false)
  private Instant expiresAt;

  private Instant completedAt;

  @Column(length = 1000)
  private String fileUrl;

  public ProductMedia(UUID id, UUID shopUuid, UUID accountId, String originalFileName,
      String contentType, long fileSize, String objectKey, Instant expiresAt) {
    this.id = id;
    this.shopUuid = shopUuid;
    this.accountId = accountId;
    this.originalFileName = originalFileName;
    this.contentType = contentType;
    this.fileSize = fileSize;
    this.objectKey = objectKey;
    this.expiresAt = expiresAt;
  }

  public void complete(Instant now, String url) {
    completedAt = now;
    fileUrl = url;
  }
}

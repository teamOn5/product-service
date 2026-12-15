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
    name = "product_image",
    uniqueConstraints = @UniqueConstraint(name = "UK_PRODUCT_IMAGE_UUID", columnNames = "image_uuid"),
    indexes = @Index(name = "IDX_PRODUCT_IMAGE_PRODUCT", columnList = "product_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductImageEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "product_image_id", nullable = false)
  private Long productImageId;

  @Column(name = "product_id", nullable = false)
  private long productId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "image_uuid", nullable = false, length = 36)
  private UUID imageUuid;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "media_id", length = 36)
  private UUID mediaId;

  @Column(name = "image_url", nullable = false, length = 1000)
  private String imageUrl;

  @Column(name = "content_type", length = 50)
  private String contentType;

  @Column(name = "size_bytes")
  private Long sizeBytes;

  @Column(name = "image_path", length = 1000)
  private String imagePath;

  @Column(name = "original_name", length = 255)
  private String originalName;

  @ColumnDefault("'PRODUCT'")
  @Column(name = "image_type", nullable = false, length = 30)
  private String imageType = "PRODUCT";

  @ColumnDefault("0")
  @Column(name = "is_representative", nullable = false, columnDefinition = "TINYINT(1)")
  private boolean isRepresentative;

  @ColumnDefault("0")
  @Column(name = "sort_order", nullable = false)
  private int sortOrder;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @CreationTimestamp
  @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime createdAt;

  @Column(name = "deleted_at", columnDefinition = "DATETIME")
  private LocalDateTime deletedAt;

  public static ProductImageEntity create(long productId, String url, String contentType,
      long sizeBytes, String type, boolean representative, int order, UUID mediaId) {
    var image = new ProductImageEntity();
    image.productId = productId;
    image.imageUuid = UUID.randomUUID();
    image.mediaId = mediaId;
    image.imageUrl = url;
    image.contentType = contentType;
    image.sizeBytes = sizeBytes;
    image.imageType = type;
    image.isRepresentative = representative;
    image.sortOrder = order;
    return image;
  }

  public void delete() {
    deletedAt = LocalDateTime.now();
  }
}

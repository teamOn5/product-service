package com.teamon5.livepick.product.domain.models;

import com.teamon5.livepick.product.domain.ProductRegistration;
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
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
    name = "product",
    uniqueConstraints = @UniqueConstraint(name = "UK_PRODUCT_UUID", columnNames = "product_uuid"),
    indexes = @Index(name = "IDX_PRODUCT_SHOP_UUID", columnList = "shop_uuid"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "product_id", nullable = false)
  private Long productId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "product_uuid", nullable = false, length = 36, updatable = false)
  private UUID productUuid;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "shop_uuid", nullable = false, length = 36)
  private UUID shopUuid;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "seller_uuid", length = 36, updatable = false)
  private UUID sellerUuid;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "category_id", nullable = false, length = 36)
  private UUID categoryId;

  @Column(name = "product_name", nullable = false, length = 200)
  private String productName;

  @Column(name = "product_description", columnDefinition = "TEXT")
  private String productDescription;

  @Column(name = "detail_content", columnDefinition = "LONGTEXT")
  private String detailContent;

  @Column(name = "regular_price", nullable = false)
  private long regularPrice;

  @Column(name = "sale_price")
  private Long salePrice;

  @Formula("coalesce(sale_price, regular_price)")
  private long effectivePrice;

  @ColumnDefault("'DRAFT'")
  @Column(name = "product_status", nullable = false, length = 30)
  private String productStatus;

  @ColumnDefault("1")
  @Column(name = "is_displayed", nullable = false, columnDefinition = "TINYINT(1)")
  private boolean displayed;

  @CreationTimestamp
  @ColumnDefault("CURRENT_TIMESTAMP")
  @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME")
  private LocalDateTime createdAt;

  @UpdateTimestamp
  @ColumnDefault("CURRENT_TIMESTAMP")
  @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime updatedAt;

  @Column(name = "deleted_at", columnDefinition = "DATETIME")
  private LocalDateTime deletedAt;

  public static ProductEntity register(
      UUID productUuid, UUID shopUuid, UUID sellerUuid, ProductRegistration registration) {
    ProductEntity product = new ProductEntity();
    product.productUuid = productUuid;
    product.shopUuid = shopUuid;
    product.sellerUuid = sellerUuid;
    product.update(registration);
    product.displayed = true;
    return product;
  }

  public void update(ProductRegistration registration) {
    categoryId = registration.categoryId();
    productName = registration.name();
    productDescription = registration.description();
    detailContent = registration.detailContent();
    regularPrice = registration.regularPrice();
    salePrice = registration.salePrice();
    productStatus = registration.saleStatus().name();
  }

  public void delete() {
    deletedAt = LocalDateTime.now();
    displayed = false;
  }
}

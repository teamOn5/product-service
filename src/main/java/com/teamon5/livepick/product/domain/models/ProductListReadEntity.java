package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
    name = "product_list_read",
    uniqueConstraints = @UniqueConstraint(
        name = "UK_PRODUCT_LIST_READ_UUID", columnNames = "product_uuid"),
    indexes = @Index(name = "IDX_PRODUCT_LIST_READ_SHOP", columnList = "shop_uuid, is_displayed"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductListReadEntity {
  @Id
  @Column(name = "product_id", nullable = false)
  private Long productId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "product_uuid", nullable = false, length = 36)
  private UUID productUuid;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "shop_uuid", nullable = false, length = 36)
  private UUID shopUuid;

  @Column(name = "shop_name", length = 100)
  private String shopName;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "category_id", nullable = false, length = 36)
  private UUID categoryId;

  @Column(name = "category_name", length = 100)
  private String categoryName;

  @Column(name = "brand_name", length = 100)
  private String brandName;

  @Column(name = "product_name", nullable = false, length = 200)
  private String productName;

  @Column(name = "product_status", nullable = false, length = 30)
  private String productStatus;

  @ColumnDefault("1")
  @Column(name = "is_displayed", nullable = false, columnDefinition = "TINYINT(1)")
  private boolean displayed;

  @ColumnDefault("0")
  @Column(name = "min_price", nullable = false)
  private long minPrice;

  @ColumnDefault("0")
  @Column(name = "max_price", nullable = false)
  private long maxPrice;

  @Column(name = "representative_image_url", length = 1000)
  private String representativeImageUrl;

  @ColumnDefault("0")
  @Column(name = "rating_avg", nullable = false, precision = 3, scale = 2)
  private BigDecimal ratingAvg = BigDecimal.ZERO;

  @ColumnDefault("0")
  @Column(name = "review_count", nullable = false)
  private long reviewCount;

  @ColumnDefault("0")
  @Column(name = "sales_count", nullable = false)
  private long salesCount;

  @UpdateTimestamp
  @ColumnDefault("CURRENT_TIMESTAMP")
  @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime updatedAt;

  public static ProductListReadEntity fromRegistration(
      ProductEntity product, String shopName, String categoryName) {
    ProductListReadEntity row = new ProductListReadEntity();
    row.productId = Objects.requireNonNull(product.getProductId(), "상품을 먼저 저장해야 합니다.");
    row.productUuid = product.getProductUuid();
    row.shopUuid = product.getShopUuid();
    row.shopName = shopName;
    row.categoryId = product.getCategoryId();
    row.categoryName = categoryName;
    row.productName = product.getProductName();
    row.productStatus = product.getProductStatus();
    row.displayed = product.isDisplayed();
    Long salePrice = product.getSalePrice();
    long price = salePrice == null ? product.getRegularPrice() : salePrice;
    row.minPrice = price;
    row.maxPrice = price;
    return row;
  }

  public void sync(ProductEntity product, String updatedCategoryName, long minPrice, long maxPrice) {
    categoryId = product.getCategoryId();
    if (updatedCategoryName != null) {
      categoryName = updatedCategoryName;
    }
    productName = product.getProductName();
    productStatus = product.getProductStatus();
    displayed = product.isDisplayed();
    this.minPrice = minPrice;
    this.maxPrice = maxPrice;
  }

  public void changeRepresentativeImage(String imageUrl) {
    representativeImageUrl = imageUrl;
  }
}

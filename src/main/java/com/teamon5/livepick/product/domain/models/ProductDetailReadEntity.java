package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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
    name = "product_detail_read",
    uniqueConstraints = @UniqueConstraint(
        name = "UK_PRODUCT_DETAIL_READ_UUID", columnNames = "product_uuid"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductDetailReadEntity {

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

  @Column(name = "product_status", nullable = false, length = 30)
  private String productStatus;

  @ColumnDefault("1")
  @Column(name = "is_displayed", nullable = false, columnDefinition = "TINYINT(1)")
  private boolean displayed = true;

  @Column(name = "representative_image_url", length = 1000)
  private String representativeImageUrl;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "image_list", columnDefinition = "JSON")
  private String imageList;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "option_list", columnDefinition = "JSON")
  private String optionList;

  @ColumnDefault("0")
  @Column(name = "stock_quantity", nullable = false)
  private int stockQuantity;

  @ColumnDefault("0")
  @Column(name = "view_count", nullable = false)
  private long viewCount;

  @ColumnDefault("0")
  @Column(name = "rating_avg", nullable = false, precision = 3, scale = 2)
  private BigDecimal ratingAvg = BigDecimal.ZERO;

  @ColumnDefault("0")
  @Column(name = "review_count", nullable = false)
  private long reviewCount;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime updatedAt;

  public static ProductDetailReadEntity fromRegistration(ProductEntity product, String shopName) {
    var detail = new ProductDetailReadEntity();
    detail.productId = product.getProductId();
    detail.productUuid = product.getProductUuid();
    detail.shopUuid = product.getShopUuid();
    detail.shopName = shopName;
    detail.sync(product);
    return detail;
  }

  public void sync(ProductEntity product) {
    categoryId = product.getCategoryId();
    productName = product.getProductName();
    productDescription = product.getProductDescription();
    detailContent = product.getDetailContent();
    regularPrice = product.getRegularPrice();
    salePrice = product.getSalePrice();
    productStatus = product.getProductStatus();
    displayed = product.isDisplayed();
  }

  public void updateContents(String representativeUrl, String images, String options, int stock) {
    representativeImageUrl = representativeUrl;
    imageList = images;
    optionList = options;
    stockQuantity = stock;
  }
}

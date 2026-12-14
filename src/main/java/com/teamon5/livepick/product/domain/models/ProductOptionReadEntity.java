package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
    name = "product_option_read",
    uniqueConstraints = @UniqueConstraint(name = "UK_PRODUCT_OPTION_READ_UUID", columnNames = "combination_uuid"),
    indexes = @Index(name = "IDX_PRODUCT_OPTION_READ_PRODUCT", columnList = "product_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductOptionReadEntity {

  @Id
  @Column(name = "option_combination_id", nullable = false)
  private Long optionCombinationId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "combination_uuid", nullable = false, length = 36)
  private UUID combinationUuid;

  @Column(name = "product_id", nullable = false)
  private long productId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "product_uuid", nullable = false, length = 36)
  private UUID productUuid;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "shop_uuid", nullable = false, length = 36)
  private UUID shopUuid;

  @Column(name = "product_name", nullable = false, length = 200)
  private String productName;

  @Column(name = "option_label", nullable = false, length = 200)
  private String optionLabel;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "option_values", columnDefinition = "JSON")
  private String optionValues;

  @Column(name = "representative_image_url", length = 1000)
  private String representativeImageUrl;

  @Column(name = "regular_unit_price", nullable = false)
  private long regularUnitPrice;

  @Column(name = "sale_unit_price", nullable = false)
  private long saleUnitPrice;

  @ColumnDefault("0")
  @Column(name = "stock_quantity", nullable = false)
  private int stockQuantity;

  @Column(name = "product_status", nullable = false, length = 30)
  private String productStatus;

  @Column(name = "combination_status", nullable = false, length = 30)
  private String combinationStatus;

  @Column(name = "is_displayed", nullable = false, columnDefinition = "TINYINT(1)")
  private boolean displayed;

  @Column(name = "availability", nullable = false, length = 20)
  private String availability;

  @Column(name = "last_event_at", nullable = false, columnDefinition = "DATETIME(6)")
  private LocalDateTime lastEventAt;

  @ColumnDefault("CURRENT_TIMESTAMP(6)")
  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(6)")
  private LocalDateTime updatedAt;

  public static ProductOptionReadEntity fromProduct(ProductEntity product,
      ProductOptionCombinationEntity combination) {
    var read = new ProductOptionReadEntity();
    read.optionCombinationId = combination.getOptionCombinationId();
    read.combinationUuid = combination.getCombinationUuid();
    read.productId = product.getProductId();
    read.productUuid = product.getProductUuid();
    read.shopUuid = product.getShopUuid();
    return read;
  }

  public void refresh(ProductEntity product, ProductOptionCombinationEntity combination,
      String values, String imageUrl, int stock) {
    optionLabel = combination.getCombinationName() == null ? "기본" : combination.getCombinationName();
    optionValues = values;
    representativeImageUrl = imageUrl;
    stockQuantity = stock;
    lastEventAt = LocalDateTime.now();
    syncProduct(product, combination);
  }

  public void syncProduct(ProductEntity product, ProductOptionCombinationEntity combination) {
    productName = product.getProductName();
    productStatus = product.getProductStatus();
    combinationStatus = combination.getCombinationStatus();
    displayed = product.isDisplayed();
    regularUnitPrice = Math.addExact(product.getRegularPrice(), combination.getAdditionalPrice());
    long basePrice = product.getSalePrice() == null
        ? product.getRegularPrice() : product.getSalePrice();
    saleUnitPrice = Math.addExact(basePrice, combination.getAdditionalPrice());
    if (!displayed || !"ON_SALE".equals(productStatus) || !"ACTIVE".equals(combinationStatus)) {
      availability = "NOT_FOR_SALE";
    } else {
      availability = stockQuantity > 0 ? "AVAILABLE" : "SOLD_OUT";
    }
  }
}

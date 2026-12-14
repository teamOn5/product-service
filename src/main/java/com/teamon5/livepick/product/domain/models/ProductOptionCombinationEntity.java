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
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
    name = "product_option_combination",
    uniqueConstraints = @UniqueConstraint(name = "UK_PRODUCT_OPTION_COMBINATION_UUID", columnNames = "combination_uuid"),
    indexes = @Index(name = "IDX_PRODUCT_OPTION_COMBINATION_PRODUCT", columnList = "product_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductOptionCombinationEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "option_combination_id", nullable = false)
  private Long optionCombinationId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "combination_uuid", nullable = false, length = 36)
  private UUID combinationUuid;

  @Column(name = "product_id", nullable = false)
  private long productId;

  @Column(name = "combination_name", length = 200)
  private String combinationName;

  @Column(name = "sku", length = 100)
  private String sku;

  @ColumnDefault("0")
  @Column(name = "additional_price", nullable = false)
  private long additionalPrice;

  @ColumnDefault("'ACTIVE'")
  @Column(name = "combination_status", nullable = false, length = 30)
  private String combinationStatus = "ACTIVE";

  @ColumnDefault("CURRENT_TIMESTAMP")
  @CreationTimestamp
  @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime createdAt;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime updatedAt;

  public static ProductOptionCombinationEntity create(long productId, String name, long price) {
    var option = new ProductOptionCombinationEntity();
    option.productId = productId;
    option.combinationUuid = UUID.randomUUID();
    option.combinationName = name;
    option.additionalPrice = price;
    return option;
  }

  public void changePrice(long price) {
    additionalPrice = price;
  }

  public void deactivate() {
    combinationStatus = "INACTIVE";
  }
}

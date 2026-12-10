package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(
    name = "product_option_key",
    indexes = @Index(name = "IDX_PRODUCT_OPTION_KEY_PRODUCT", columnList = "product_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductOptionKeyEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "option_key_id", nullable = false)
  private Long optionKeyId;

  @Column(name = "product_id", nullable = false)
  private long productId;

  @Column(name = "option_name", nullable = false, length = 100)
  private String optionName;

  @ColumnDefault("1")
  @Column(name = "option_depth", nullable = false)
  private int optionDepth = 1;

  @ColumnDefault("0")
  @Column(name = "sort_order", nullable = false)
  private int sortOrder;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @CreationTimestamp
  @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime createdAt;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime updatedAt;

  public static ProductOptionKeyEntity create(long productId, String name, int position) {
    var key = new ProductOptionKeyEntity();
    key.productId = productId;
    key.optionName = name;
    key.optionDepth = position + 1;
    key.sortOrder = position;
    return key;
  }
}

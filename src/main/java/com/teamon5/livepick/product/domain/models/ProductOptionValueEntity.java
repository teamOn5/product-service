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

@Entity
@Table(
    name = "product_option_value",
    indexes = @Index(name = "IDX_PRODUCT_OPTION_VALUE_KEY", columnList = "option_key_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductOptionValueEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "option_value_id", nullable = false)
  private Long optionValueId;

  @Column(name = "option_key_id", nullable = false)
  private long optionKeyId;

  @Column(name = "option_value_name", nullable = false, length = 100)
  private String optionValueName;

  @ColumnDefault("0")
  @Column(name = "sort_order", nullable = false)
  private int sortOrder;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @CreationTimestamp
  @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime createdAt;

  public static ProductOptionValueEntity create(long keyId, String name, int position) {
    var value = new ProductOptionValueEntity();
    value.optionKeyId = keyId;
    value.optionValueName = name;
    value.sortOrder = position;
    return value;
  }
}

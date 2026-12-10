package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@IdClass(ProductOptionCombinationValueEntity.Key.class)
@Table(name = "product_option_combination_value")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductOptionCombinationValueEntity {

  @Id
  @Column(name = "option_combination_id", nullable = false)
  private Long optionCombinationId;

  @Id
  @Column(name = "option_value_id", nullable = false)
  private Long optionValueId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "option_combination_id", insertable = false, updatable = false,
      foreignKey = @ForeignKey(name = "FK_PRODUCT_OPTION_COMBINATION_VALUE_COMBINATION"))
  private ProductOptionCombinationEntity optionCombination;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "option_value_id", insertable = false, updatable = false,
      foreignKey = @ForeignKey(name = "FK_product_option_value_TO_product_option_combination_value_1"))
  private ProductOptionValueEntity optionValue;

  public static ProductOptionCombinationValueEntity link(
      ProductOptionCombinationEntity combination, ProductOptionValueEntity value) {
    var link = new ProductOptionCombinationValueEntity();
    link.optionCombinationId = combination.getOptionCombinationId();
    link.optionValueId = value.getOptionValueId();
    link.optionCombination = combination;
    link.optionValue = value;
    return link;
  }

  public record Key(Long optionCombinationId, Long optionValueId) implements Serializable {}
}

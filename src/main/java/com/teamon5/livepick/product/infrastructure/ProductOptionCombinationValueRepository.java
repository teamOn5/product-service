package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductOptionCombinationValueEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductOptionCombinationValueRepository
    extends JpaRepository<ProductOptionCombinationValueEntity, ProductOptionCombinationValueEntity.Key> {

  @Query("""
      select link.optionCombinationId as combinationId, key.optionName as name,
        value.optionValueName as value
      from ProductOptionCombinationValueEntity link
      join link.optionValue value
      join ProductOptionKeyEntity key on key.optionKeyId = value.optionKeyId
      where link.optionCombinationId in :optionIds
      order by key.sortOrder, key.optionKeyId
      """)
  List<OptionSelection> findSelections(Collection<Long> optionIds);

  interface OptionSelection {

    long getCombinationId();

    String getName();

    String getValue();
  }
}

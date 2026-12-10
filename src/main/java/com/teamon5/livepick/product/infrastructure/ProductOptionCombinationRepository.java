package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductOptionCombinationEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductOptionCombinationRepository
    extends JpaRepository<ProductOptionCombinationEntity, Long> {

  List<ProductOptionCombinationEntity> findByProductId(long productId);

  List<ProductOptionCombinationEntity>
      findByProductIdInAndCombinationStatusOrderByOptionCombinationId(
          Collection<Long> productIds, String status);
}

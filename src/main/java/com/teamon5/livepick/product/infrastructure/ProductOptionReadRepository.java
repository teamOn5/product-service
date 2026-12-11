package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductOptionReadEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductOptionReadRepository extends JpaRepository<ProductOptionReadEntity, Long> {

  List<ProductOptionReadEntity> findByProductId(long productId);

  java.util.Optional<ProductOptionReadEntity> findByProductIdAndCombinationUuid(
      long productId, java.util.UUID combinationUuid);

  org.springframework.data.domain.Page<ProductOptionReadEntity> findByProductIdOrderByOptionCombinationId(
      long productId, org.springframework.data.domain.Pageable pageable);

  void deleteByProductId(long productId);
}

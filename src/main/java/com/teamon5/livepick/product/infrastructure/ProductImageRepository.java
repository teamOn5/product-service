package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductImageEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductImageRepository extends JpaRepository<ProductImageEntity, Long> {

  List<ProductImageEntity> findByProductIdInAndDeletedAtIsNullOrderBySortOrderAscProductImageIdAsc(
      Collection<Long> productIds);
}

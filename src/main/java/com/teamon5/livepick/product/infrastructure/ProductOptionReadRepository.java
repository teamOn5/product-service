package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductOptionReadEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductOptionReadRepository extends JpaRepository<ProductOptionReadEntity, Long> {

  List<ProductOptionReadEntity> findByProductId(long productId);

  void deleteByProductId(long productId);
}

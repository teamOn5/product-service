package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductOptionKeyEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductOptionKeyRepository extends JpaRepository<ProductOptionKeyEntity, Long> {

  List<ProductOptionKeyEntity> findByProductIdOrderByOptionKeyId(long productId);
}

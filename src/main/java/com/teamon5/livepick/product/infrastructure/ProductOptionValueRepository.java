package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductOptionValueEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductOptionValueRepository extends JpaRepository<ProductOptionValueEntity, Long> {

  List<ProductOptionValueEntity> findByOptionKeyIdInOrderByOptionValueId(Collection<Long> keyIds);
}

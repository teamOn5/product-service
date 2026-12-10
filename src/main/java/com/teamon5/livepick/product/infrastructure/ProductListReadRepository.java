package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductListReadEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductListReadRepository extends JpaRepository<ProductListReadEntity, Long> {}

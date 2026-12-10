package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductDetailReadEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductDetailReadRepository extends JpaRepository<ProductDetailReadEntity, Long> {}

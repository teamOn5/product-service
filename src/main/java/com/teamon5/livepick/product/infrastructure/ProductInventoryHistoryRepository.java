package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductInventoryHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductInventoryHistoryRepository
    extends JpaRepository<ProductInventoryHistoryEntity, Long> {}

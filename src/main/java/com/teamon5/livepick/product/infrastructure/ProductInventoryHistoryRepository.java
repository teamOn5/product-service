package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductInventoryHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductInventoryHistoryRepository
    extends JpaRepository<ProductInventoryHistoryEntity, Long> {

  java.util.Optional<ProductInventoryHistoryEntity> findByRequestUuid(java.util.UUID requestUuid);

  @org.springframework.data.jpa.repository.Query("""
      select coalesce(sum(h.quantityChange), 0) from ProductInventoryHistoryEntity h
      where h.referenceUuid = :deduction and h.movementType = 'RESTORATION'
      """)
  long restoredQuantity(java.util.UUID deduction);
}

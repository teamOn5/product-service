package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductInventoryEntity;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductInventoryRepository extends JpaRepository<ProductInventoryEntity, Long> {

  List<ProductInventoryEntity> findByOptionCombinationIdIn(Collection<Long> optionIds);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<ProductInventoryEntity> findByOptionCombinationId(long optionId);
}

package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductMedia;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ProductMediaRepository extends JpaRepository<ProductMedia, UUID> {

  Optional<ProductMedia> findByIdAndShopUuidAndAccountId(UUID id, UUID shopUuid, UUID accountId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<ProductMedia> findForUpdateByIdAndShopUuidAndAccountId(
      UUID id, UUID shopUuid, UUID accountId);
}

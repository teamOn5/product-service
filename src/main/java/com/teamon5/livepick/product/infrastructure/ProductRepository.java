package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;

public interface ProductRepository extends
    JpaRepository<ProductEntity, Long>, JpaSpecificationExecutor<ProductEntity> {

  Optional<ProductEntity> findByShopUuidAndProductUuidAndDeletedAtIsNull(
      UUID shopUuid, UUID productUuid);

  Optional<ProductEntity> findByProductUuidAndDeletedAtIsNullAndDisplayedTrueAndProductStatusNot(
      UUID productUuid, String excludedStatus);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<ProductEntity> findForUpdateByShopUuidAndProductUuidAndDeletedAtIsNull(
      UUID shopUuid, UUID productUuid);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<ProductEntity> findForUpdateByProductId(long productId);

  interface ListItem {

    long getProductId();

    UUID getSellerUuid();

    UUID getProductUuid();

    UUID getShopUuid();

    UUID getCategoryId();

    String getProductName();

    long getRegularPrice();

    Long getSalePrice();

    String getProductStatus();

    boolean isDisplayed();
  }
}

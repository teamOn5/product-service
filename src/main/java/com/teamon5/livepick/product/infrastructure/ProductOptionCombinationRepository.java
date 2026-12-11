package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductOptionCombinationEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductOptionCombinationRepository
    extends JpaRepository<ProductOptionCombinationEntity, Long> {

  @org.springframework.data.jpa.repository.Query("""
      select c.productId from ProductOptionCombinationEntity c where c.combinationUuid = :uuid
      """)
  Optional<Long> productIdOf(UUID uuid);

  @org.springframework.data.jpa.repository.Query("""
      select c.combinationUuid from ProductOptionCombinationEntity c where c.optionCombinationId = :id
      """)
  Optional<UUID> uuidOf(long id);

  @org.springframework.data.jpa.repository.Query("""
      select c.combinationUuid from ProductOptionCombinationEntity c
      where c.productId = :productId and c.combinationStatus = 'ACTIVE'
        and not exists (select 1 from ProductOptionCombinationValueEntity v
                        where v.optionCombinationId = c.optionCombinationId)
      """)
  Optional<UUID> findDefaultOption(long productId);

  Optional<ProductOptionCombinationEntity> findByCombinationUuid(UUID uuid);

  Optional<ProductOptionCombinationEntity> findByProductIdAndCombinationUuidAndCombinationStatus(
      long productId, UUID uuid, String status);

  Page<ProductOptionCombinationEntity>
      findByProductIdAndCombinationStatusOrderByOptionCombinationId(
          long productId, String status, Pageable pageable);

  long countByProductIdAndCombinationStatus(long productId, String status);

  List<ProductOptionCombinationEntity> findByProductId(long productId);

  List<ProductOptionCombinationEntity>
      findByProductIdInAndCombinationStatusOrderByOptionCombinationId(
          Collection<Long> productIds, String status);
}

package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.application.InternalProductOptionSummary;
import com.teamon5.livepick.product.application.InternalProductSummary;
import com.teamon5.livepick.product.domain.models.ProductListReadEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductListReadRepository extends JpaRepository<ProductListReadEntity, Long> {

  @Query("""
      select new com.teamon5.livepick.product.application.InternalProductSummary(
          p.productUuid, p.shopUuid, p.productName, r.representativeImageUrl,
          p.productStatus, r.minPrice, r.maxPrice)
      from ProductEntity p join ProductListReadEntity r on r.productId = p.productId
      where p.productUuid in :ids and p.deletedAt is null
        and p.displayed = true and p.productStatus <> 'DRAFT'
      """)
  List<InternalProductSummary> findVisibleSummaries(@Param("ids") Collection<UUID> ids);

  @Query("""
      select new com.teamon5.livepick.product.application.InternalProductOptionSummary(
          p.productUuid, p.shopUuid, p.productName, r.representativeImageUrl,
          p.productStatus, r.minPrice, r.maxPrice, o.combinationUuid, o.optionLabel)
      from ProductEntity p
      join ProductListReadEntity r on r.productId = p.productId
      join ProductOptionReadEntity o on o.productId = p.productId
      where p.productUuid = :productUuid and o.combinationUuid = :optionUuid
        and p.deletedAt is null and p.displayed = true and p.productStatus <> 'DRAFT'
        and o.combinationStatus = 'ACTIVE'
      """)
  Optional<InternalProductOptionSummary> findVisibleOption(
      @Param("productUuid") UUID productUuid, @Param("optionUuid") UUID optionUuid);

  @Query("""
      select new com.teamon5.livepick.product.application.InternalProductOptionSummary(
          p.productUuid, p.shopUuid, p.productName, r.representativeImageUrl,
          p.productStatus, r.minPrice, r.maxPrice, o.combinationUuid, o.optionLabel)
      from ProductEntity p
      join ProductListReadEntity r on r.productId = p.productId
      join ProductOptionReadEntity o on o.productId = p.productId
      where p.productUuid = :productUuid
        and p.deletedAt is null and p.displayed = true and p.productStatus <> 'DRAFT'
        and o.combinationStatus = 'ACTIVE'
      order by o.optionCombinationId
      """)
  List<InternalProductOptionSummary> findVisibleOptions(
      @Param("productUuid") UUID productUuid, Pageable pageable);
}

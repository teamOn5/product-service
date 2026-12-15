package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.models.ProductImageEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductImageRepository extends JpaRepository<ProductImageEntity, Long> {

  List<ProductImageEntity> findByProductIdInAndDeletedAtIsNullOrderBySortOrderAscProductImageIdAsc(
      Collection<Long> productIds);

  Optional<ProductImageEntity> findByImageUuidAndDeletedAtIsNull(UUID imageUuid);

  Optional<ProductImageEntity> findFirstByMediaIdAndDeletedAtIsNull(UUID mediaId);

  @Query("""
      select i from ProductImageEntity i
      where i.deletedAt is null
        and (i.imagePath like concat('%', :fileId, '%')
          or i.imageUrl like concat('%', :fileId, '%'))
      order by i.productImageId asc
      """)
  List<ProductImageEntity> findByPathOrUrlContaining(@Param("fileId") String fileId);

  default Optional<ProductImageEntity> findFirstByFileId(String fileId) {
    var matched = findByPathOrUrlContaining(fileId);
    if (!matched.isEmpty()) {
      return Optional.of(matched.getFirst());
    }
    try {
      return findFirstByMediaIdAndDeletedAtIsNull(UUID.fromString(fileId));
    } catch (IllegalArgumentException ignored) {
      return Optional.empty();
    }
  }
}

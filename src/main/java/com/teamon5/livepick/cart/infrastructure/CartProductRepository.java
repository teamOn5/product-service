package com.teamon5.livepick.cart.infrastructure;

import com.teamon5.livepick.cart.domain.models.CartProduct;
import com.teamon5.livepick.product.domain.models.ProductOptionCombinationEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface CartProductRepository extends Repository<ProductOptionCombinationEntity, Long> {

  String OPTION = """
      select new com.teamon5.livepick.cart.domain.models.CartProduct(
          o.combinationUuid, p.productUuid, p.shopUuid, p.productName,
          r.shopName, coalesce(v.optionLabel, o.combinationName), r.representativeImageUrl,
          p.regularPrice + o.additionalPrice, p.effectivePrice + o.additionalPrice,
          coalesce(i.stockQuantity, 0),
          case when p.deletedAt is null and p.displayed = true and p.productStatus = 'ON_SALE'
              and o.combinationStatus = 'ACTIVE' then true else false end)
      from ProductOptionCombinationEntity o
      join ProductEntity p on p.productId = o.productId
      left join ProductInventoryEntity i on i.optionCombinationId = o.optionCombinationId
      left join ProductListReadEntity r on r.productId = p.productId
      left join ProductOptionReadEntity v on v.optionCombinationId = o.optionCombinationId
      """;

  @Query(OPTION + " where o.combinationUuid = :optionId")
  Optional<CartProduct> findOption(UUID optionId);

  @Query(OPTION + " where o.combinationUuid in :optionIds")
  List<CartProduct> findOptions(Collection<UUID> optionIds);

  @Query(OPTION + """
      where p.productUuid = :productId and p.deletedAt is null and p.displayed = true
        and p.productStatus = 'ON_SALE' and o.combinationStatus = 'ACTIVE'
      order by o.optionCombinationId
      """)
  List<CartProduct> findProductOptions(UUID productId);
}

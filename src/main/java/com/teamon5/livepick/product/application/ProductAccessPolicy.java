package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.application.ProductCatalog.ProductNotFound;
import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.domain.models.ProductEntity;
import com.teamon5.livepick.product.infrastructure.ProductRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import static com.teamon5.livepick.product.domain.ProductFailure.Kind.SHOP_ACCESS_DENIED;

@Service
@RequiredArgsConstructor
public class ProductAccessPolicy {

  private final ProductRepository products;

  ProductEntity ownedProduct(UUID actor, UUID shop, UUID product) {
    var current = products.findByShopUuidAndProductUuidAndDeletedAtIsNull(shop, product)
        .orElseThrow(ProductNotFound::new);
    return verifyCreator(current, actor);
  }

  public ProductEntity lockOwned(UUID actor, UUID shop, UUID product) {
    var current = products.findForUpdateByShopUuidAndProductUuidAndDeletedAtIsNull(shop, product)
        .orElseThrow(ProductNotFound::new);
    return verifyCreator(current, actor);
  }

  private ProductEntity verifyCreator(ProductEntity product, UUID actor) {
    if (!actor.equals(product.getSellerUuid())) {
      throw new ProductFailure(SHOP_ACCESS_DENIED);
    }
    return product;
  }
}

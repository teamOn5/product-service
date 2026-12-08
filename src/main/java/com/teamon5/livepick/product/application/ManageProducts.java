package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.domain.ProductRegistration;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Detail;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Page;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Query;
import com.teamon5.livepick.product.infrastructure.ProductRegistrationReferences;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class ManageProducts {

  private final JdbcProductCatalog catalog;
  private final ProductRegistrationReferences references;

  public ManageProducts(JdbcProductCatalog catalog, ProductRegistrationReferences references) {
    this.catalog = catalog;
    this.references = references;
  }

  @Transactional(readOnly = true)
  public Page listSeller(UUID seller, UUID shop, Query query) {
    references.authorizedShopName(seller, shop);
    return catalog.list(shop, false, query);
  }

  @Transactional(readOnly = true)
  public Detail getSeller(UUID seller, UUID shop, UUID product) {
    references.authorizedShopName(seller, shop);
    return requireProduct(catalog.find(shop, product, false, false));
  }

  @Transactional(readOnly = true)
  public Page listPublic(Query query) {
    return catalog.list(null, true, query);
  }

  @Transactional(readOnly = true)
  public Detail getPublic(UUID product) {
    return requireProduct(catalog.find(null, product, true, false));
  }

  @Transactional
  public Detail update(UUID seller, UUID shop, UUID product, Patch patch) {
    references.authorizedShopName(seller, shop);
    String categoryName = patch.categoryUuid() == null ? null
        : references.activeCategoryName(patch.categoryUuid());
    Detail existing = requireProduct(catalog.find(shop, product, false, true));
    var current = existing.product();
    Long salePrice = patch.clearSalePrice() ? null : orCurrent(patch.salePrice(), current.salePrice());
    if (patch.clearSalePrice() && patch.salePrice() != null) {
      throw new IllegalArgumentException("할인가 설정과 해제를 동시에 요청할 수 없습니다.");
    }
    if (patch.saleStatus() == ProductRegistration.SaleStatus.DRAFT) {
      throw new IllegalArgumentException("판매 상태를 선택해 주세요.");
    }
    var updated = new ProductRegistration(orCurrent(patch.categoryUuid(), current.categoryUuid()),
        orCurrent(patch.productName(), current.productName()),
        orCurrent(patch.productDescription(), existing.productDescription()),
        orCurrent(patch.regularPrice(), current.regularPrice()), salePrice,
        orCurrent(patch.saleStatus(), ProductRegistration.SaleStatus.valueOf(current.saleStatus())));
    catalog.update(shop, product, updated, categoryName,
        patch.regularPrice() != null || patch.salePrice() != null || patch.clearSalePrice());
    return requireProduct(catalog.find(shop, product, false, false));
  }

  @Transactional
  public void delete(UUID seller, UUID shop, UUID product) {
    references.authorizedShopName(seller, shop);
    requireProduct(catalog.find(shop, product, false, true));
    catalog.delete(shop, product);
  }

  private static Detail requireProduct(Detail detail) {
    if (detail == null) {
      throw new ProductNotFound();
    }
    return detail;
  }

  private static <T> T orCurrent(T value, T current) {
    return value == null ? current : value;
  }

  public static final class ProductNotFound extends RuntimeException {}

  public record Patch(UUID categoryUuid, String productName, String productDescription,
                      Long regularPrice, Long salePrice, boolean clearSalePrice,
                      ProductRegistration.SaleStatus saleStatus) {}
}

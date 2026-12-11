package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.application.ProductCatalog.Detail;
import com.teamon5.livepick.product.application.ProductCatalog.Page;
import com.teamon5.livepick.product.application.ProductCatalog.ProductNotFound;
import com.teamon5.livepick.product.application.ProductCatalog.Query;
import com.teamon5.livepick.product.domain.ProductInputException;
import com.teamon5.livepick.product.domain.ProductRegistration;
import com.teamon5.livepick.product.domain.models.ProductEntity;
import com.teamon5.livepick.product.infrastructure.ProductDetailReadRepository;
import com.teamon5.livepick.product.infrastructure.ProductListReadRepository;
import com.teamon5.livepick.product.infrastructure.ProductOptionReadRepository;
import com.teamon5.livepick.product.infrastructure.ProductRepository;
import com.teamon5.livepick.product.infrastructure.ShopClient;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ManageProducts {

  private final ProductCatalog catalog;
  private final ProductRepository products;
  private final ProductListReadRepository productList;
  private final ProductDetailReadRepository productDetails;
  private final ProductOptionReadRepository optionReads;
  private final ProductContentsStore contents;
  private final ShopClient shops;
  private final ProductAccessPolicy access;
  private final ProductViewRefresher views;

  @Transactional
  public UUID createProduct(UUID sellerId, UUID shopId, ProductRegistration product,
      ProductContents input) {
    if (product.saleStatus() == ProductRegistration.SaleStatus.DRAFT) {
      throw new ProductInputException("판매 상태를 선택해 주세요.");
    }
    if (input.representativeImage() == null || input.options() == null || input.options().isEmpty()) {
      throw new ProductInputException("대표 이미지와 옵션별 재고를 입력해 주세요.");
    }
    if (input.options().stream().anyMatch(option -> option.combinationUuid() != null)) {
      throw new ProductInputException("상품 등록 시 기존 옵션 UUID를 지정할 수 없습니다.");
    }
    String shopName = shops.authorizedShopName(sellerId, shopId);
    String categoryName = shops.activeCategoryName(product.categoryId());
    var saved = products.save(ProductEntity.register(UUID.randomUUID(), shopId, sellerId, product));
    contents.update(saved.getProductId(), input, sellerId);
    views.refreshViews(saved, shopName, categoryName, contents.get(saved.getProductId()));
    return saved.getProductUuid();
  }

  @Transactional(readOnly = true)
  public Page listSeller(UUID seller, UUID shop, Query query) {
    shops.authorizedShopName(seller, shop);
    return catalog.listSeller(shop, query);
  }

  @Transactional(readOnly = true)
  public Detail getSeller(UUID seller, UUID shop, UUID product) {
    shops.authorizedShopName(seller, shop);
    return products.findByShopUuidAndProductUuidAndDeletedAtIsNull(shop, product)
        .map(catalog::detail).orElseThrow(ProductNotFound::new);
  }

  @Transactional
  public Detail update(UUID seller, UUID shop, UUID product, Patch patch, ProductContents input) {
    String shopName = shops.authorizedShopName(seller, shop);
    String categoryName = patch.categoryUuid() == null ? null
        : shops.activeCategoryName(patch.categoryUuid());
    ProductEntity current = access.lockOwned(seller, shop, product);
    Long salePrice = patch.clearSalePrice() ? null : orCurrent(patch.salePrice(), current.getSalePrice());
    if (patch.clearSalePrice() && patch.salePrice() != null) {
      throw new ProductInputException("할인가 설정과 해제를 동시에 요청할 수 없습니다.");
    }
    if (patch.saleStatus() == ProductRegistration.SaleStatus.DRAFT) {
      throw new ProductInputException("판매 상태를 선택해 주세요.");
    }
    var saleStatus = patch.saleStatus() != null ? patch.saleStatus()
        : ProductRegistration.SaleStatus.valueOf(current.getProductStatus());
    var updated = new ProductRegistration(orCurrent(patch.categoryUuid(), current.getCategoryId()),
        orCurrent(patch.productName(), current.getProductName()),
        orCurrent(patch.productDescription(), current.getProductDescription()),
        orCurrent(patch.detailContent(), current.getDetailContent()),
        orCurrent(patch.regularPrice(), current.getRegularPrice()), salePrice, saleStatus);
    current.update(updated);
    contents.update(current.getProductId(), input, seller);
    ProductContents snapshot = contents.get(current.getProductId());
    views.refreshViews(current, shopName, categoryName, snapshot);
    return Detail.from(current, snapshot);
  }

  @Transactional
  public void delete(UUID seller, UUID shop, UUID product) {
    shops.authorizedShopName(seller, shop);
    ProductEntity current = access.lockOwned(seller, shop, product);
    current.delete();
    contents.delete(current.getProductId());
    productList.deleteById(current.getProductId());
    productDetails.deleteById(current.getProductId());
    optionReads.deleteByProductId(current.getProductId());
  }

  private static <T> T orCurrent(T value, T current) {
    return value == null ? current : value;
  }

  public record Patch(UUID categoryUuid, String productName, String productDescription,
                      String detailContent,
                      Long regularPrice, Long salePrice, boolean clearSalePrice,
                      ProductRegistration.SaleStatus saleStatus) {}
}

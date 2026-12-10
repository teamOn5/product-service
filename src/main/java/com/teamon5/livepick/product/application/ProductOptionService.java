package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.application.ProductCatalog.ProductNotFound;
import com.teamon5.livepick.product.application.ProductContents.Option;
import com.teamon5.livepick.product.domain.models.ProductEntity;
import com.teamon5.livepick.product.domain.models.ProductOptionCombinationEntity;
import com.teamon5.livepick.product.infrastructure.ProductOptionCombinationRepository;
import com.teamon5.livepick.product.infrastructure.ProductRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductOptionService {

  private final ManageProducts management;
  private final ProductRepository products;
  private final ProductOptionCombinationRepository combinations;
  private final ProductContentsStore contents;

  public record OptionPage(List<Option> content, int page, int size, long totalElements) {}

  public OptionPage listOptions(UUID actor, UUID shop, UUID product, int page, int size) {
    long id = ownedProduct(actor, shop, product).getProductId();
    var rows = combinations.findByProductIdAndCombinationStatusOrderByOptionCombinationId(
        id, "ACTIVE", PageRequest.of(page, size));
    return new OptionPage(contents.readOptions(rows.getContent()).getOrDefault(id, List.of()),
        page, size, rows.getTotalElements());
  }

  public Option getOption(UUID actor, UUID shop, UUID product, UUID option) {
    long id = ownedProduct(actor, shop, product).getProductId();
    return readOption(findOption(id, option));
  }

  @Transactional
  public Option createOption(UUID actor, UUID shop, UUID product, Option input) {
    String shopName = management.authorizedShopName(actor, shop);
    var owned = lockOwned(actor, shop, product);
    var ids = contents.updateOptions(owned.getProductId(), List.of(input), actor, false);
    refresh(owned, shopName);
    return readOption(findOption(owned.getProductId(), ids.iterator().next()));
  }

  @Transactional
  public Option updateOption(UUID actor, UUID shop, UUID product, UUID option,
      Long additionalPrice, Integer stockQuantity) {
    String shopName = management.authorizedShopName(actor, shop);
    var owned = lockOwned(actor, shop, product);
    var row = findOption(owned.getProductId(), option);
    if (additionalPrice != null) {
      row.changePrice(additionalPrice);
    }
    if (stockQuantity != null) {
      contents.setStock(row.getOptionCombinationId(), stockQuantity, actor);
    }
    refresh(owned, shopName);
    return readOption(row);
  }

  @Transactional
  public void deleteOption(UUID actor, UUID shop, UUID product, UUID option) {
    String shopName = management.authorizedShopName(actor, shop);
    var owned = lockOwned(actor, shop, product);
    long id = owned.getProductId();
    var row = findOption(id, option);
    if (combinations.countByProductIdAndCombinationStatus(id, "ACTIVE") == 1) {
      throw new IllegalArgumentException("상품에는 하나 이상의 판매 옵션이 필요합니다.");
    }
    row.deactivate();
    refresh(owned, shopName);
  }

  private ProductEntity ownedProduct(UUID actor, UUID shop, UUID product) {
    management.authorizedShopName(actor, shop);
    var owned = products.findByShopUuidAndProductUuidAndDeletedAtIsNull(shop, product)
        .orElseThrow(ProductNotFound::new);
    ManageProducts.requireCreator(owned, actor);
    return owned;
  }

  private ProductEntity lockOwned(UUID actor, UUID shop, UUID product) {
    var owned = management.lockProduct(shop, product);
    ManageProducts.requireCreator(owned, actor);
    return owned;
  }

  private ProductOptionCombinationEntity findOption(long productId, UUID uuid) {
    return combinations.findByProductIdAndCombinationUuidAndCombinationStatus(
        productId, uuid, "ACTIVE").orElseThrow(OptionNotFound::new);
  }

  public static class OptionNotFound extends RuntimeException {}

  private Option readOption(ProductOptionCombinationEntity row) {
    return contents.readOptions(List.of(row)).get(row.getProductId()).get(0);
  }

  private void refresh(ProductEntity product, String shopName) {
    management.refreshViews(product, shopName, null, contents.get(product.getProductId()));
  }
}

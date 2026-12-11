package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.application.ProductContents.Selection;
import com.teamon5.livepick.product.application.ProductContents.Option;
import com.teamon5.livepick.product.domain.models.ProductEntity;
import com.teamon5.livepick.product.domain.models.ProductOptionCombinationEntity;
import com.teamon5.livepick.product.infrastructure.ProductOptionCombinationRepository;
import com.teamon5.livepick.product.infrastructure.ShopClient;
import com.teamon5.livepick.product.domain.ProductInputException;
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

  private final ProductViewRefresher views;
  private final ProductAccessPolicy access;
  private final ShopClient shops;
  private final ProductOptionCombinationRepository combinations;
  private final ProductContentsStore contents;

  public record OptionInfo(UUID combinationUuid, List<Selection> values, long additionalPrice) {}

  public record OptionPage(List<OptionInfo> content, int page, int size, long totalElements) {}

  public OptionPage listOptions(UUID actor, UUID shop, UUID product, int page, int size) {
    long id = ownedProduct(actor, shop, product).getProductId();
    var rows = combinations.findByProductIdAndCombinationStatusOrderByOptionCombinationId(
        id, "ACTIVE", PageRequest.of(page, size));
    return new OptionPage(describe(rows.getContent()),
        page, size, rows.getTotalElements());
  }

  public OptionInfo getOption(UUID actor, UUID shop, UUID product, UUID option) {
    long id = ownedProduct(actor, shop, product).getProductId();
    return readOption(findOption(id, option));
  }

  @Transactional
  public OptionInfo createOption(UUID actor, UUID shop, UUID product, Option input) {
    String shopName = shops.authorizedShopName(actor, shop);
    var owned = access.lockOwned(actor, shop, product);
    var ids = contents.updateOptions(owned.getProductId(), List.of(input), actor, false);
    refresh(owned, shopName);
    return readOption(findOption(owned.getProductId(), ids.iterator().next()));
  }

  @Transactional
  public OptionInfo updateOption(UUID actor, UUID shop, UUID product, UUID option,
      long additionalPrice) {
    String shopName = shops.authorizedShopName(actor, shop);
    var owned = access.lockOwned(actor, shop, product);
    var row = findOption(owned.getProductId(), option);
    row.changePrice(additionalPrice);
    refresh(owned, shopName);
    return readOption(row);
  }

  @Transactional
  public void deleteOption(UUID actor, UUID shop, UUID product, UUID option) {
    String shopName = shops.authorizedShopName(actor, shop);
    var owned = access.lockOwned(actor, shop, product);
    long id = owned.getProductId();
    var row = findOption(id, option);
    if (combinations.countByProductIdAndCombinationStatus(id, "ACTIVE") == 1) {
      throw new ProductInputException("상품에는 하나 이상의 판매 옵션이 필요합니다.");
    }
    row.deactivate();
    refresh(owned, shopName);
  }

  private ProductEntity ownedProduct(UUID actor, UUID shop, UUID product) {
    shops.authorizedShopName(actor, shop);
    return access.ownedProduct(actor, shop, product);
  }

  private ProductOptionCombinationEntity findOption(long productId, UUID uuid) {
    return combinations.findByProductIdAndCombinationUuidAndCombinationStatus(
        productId, uuid, "ACTIVE").orElseThrow(OptionNotFound::new);
  }

  public static class OptionNotFound extends RuntimeException {}

  private OptionInfo readOption(ProductOptionCombinationEntity row) {
    return describe(List.of(row)).get(0);
  }

  private List<OptionInfo> describe(List<ProductOptionCombinationEntity> rows) {
    var selected = contents.selections(rows.stream()
        .map(ProductOptionCombinationEntity::getOptionCombinationId).toList());
    return rows.stream().map(row -> new OptionInfo(row.getCombinationUuid(),
        selected.getOrDefault(row.getOptionCombinationId(), List.of()), row.getAdditionalPrice())).toList();
  }

  private void refresh(ProductEntity product, String shopName) {
    views.refreshViews(product, shopName, null, contents.get(product.getProductId()));
  }
}

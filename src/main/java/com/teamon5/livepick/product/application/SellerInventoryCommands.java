package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.domain.ProductFailure.Kind;
import com.teamon5.livepick.product.infrastructure.ProductInventoryRepository;
import com.teamon5.livepick.product.infrastructure.ProductOptionCombinationRepository;
import com.teamon5.livepick.product.infrastructure.ShopClient;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SellerInventoryCommands {

  private final ShopClient shops;
  private final ProductAccessPolicy access;
  private final ProductOptionCombinationRepository options;
  private final ProductInventoryRepository inventory;
  private final ProductContentsStore contents;
  private final ProductViewRefresher views;

  public record Stock(UUID optionUuid, int stockQuantity) {}

  public Stock save(UUID actor, UUID shop, UUID product, UUID option, Integer expected, int quantity) {
    shops.authorizedShopName(actor, shop);
    var owned = access.lockOwned(actor, shop, product);
    long id = options.findByProductIdAndCombinationUuidAndCombinationStatus(
        owned.getProductId(), option, "ACTIVE").orElseThrow(ProductOptionService.OptionNotFound::new)
        .getOptionCombinationId();
    boolean exists = inventory.findByOptionCombinationId(id).isPresent();
    if (expected == null && exists) {
      throw new ProductFailure(Kind.STOCK_CONFLICT);
    }
    if (expected != null && !exists) {
      throw new InventoryNotFound();
    }
    contents.setStock(id, quantity, expected == null ? 0 : expected, actor);
    views.refreshInventory(owned);
    return new Stock(option, quantity);
  }

  public static class InventoryNotFound extends RuntimeException {}
}

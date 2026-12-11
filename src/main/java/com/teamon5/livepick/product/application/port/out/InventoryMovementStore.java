package com.teamon5.livepick.product.application.port.out;

import java.util.Optional;
import java.util.UUID;

public interface InventoryMovementStore {

  record Receipt(UUID option, UUID reference, int change, int after) {}
  record Stock(UUID option, long productId, long combinationId, long inventoryId,
               boolean forSale, int quantity) {}

  record SellerStock(long productId, long combinationId, Integer quantity) {}

  SellerStock lockSellerStock(UUID actor, UUID shop, UUID product, UUID option);

  void saveSellerStock(SellerStock stock, UUID actor, int quantity);

  Stock lockStock(UUID option);
  Optional<Receipt> receipt(UUID request);
  long restoredQuantity(UUID deduction);
  void record(Stock stock, UUID request, UUID reference, int delta, int after);
}

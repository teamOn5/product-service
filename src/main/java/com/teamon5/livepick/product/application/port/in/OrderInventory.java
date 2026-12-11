package com.teamon5.livepick.product.application.port.in;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OrderInventory {

  record Item(UUID orderItemUuid, UUID optionUuid, int quantity) {}

  record Reservation(UUID orderId, String status, Instant expiresAt) {}

  Reservation reserve(UUID orderId, Instant expiresAt, List<Item> items);

  record StockItem(UUID productUuid, UUID optionCombinationUuid, int quantity) {}

  record PaidItem(UUID orderItemUuid, UUID productUuid, UUID optionCombinationUuid, int quantity) {}

  void reserveStock(UUID orderId, List<StockItem> items);

  void paid(UUID orderId);

  void paid(UUID orderId, List<PaidItem> items);

  void canceled(UUID orderId, boolean wasPaid);

  record CanceledItem(UUID orderItemUuid, int quantity) {}

  void cancelItems(UUID orderId, boolean wasPaid, boolean full, List<CanceledItem> items);

  void expire(UUID orderId);
}

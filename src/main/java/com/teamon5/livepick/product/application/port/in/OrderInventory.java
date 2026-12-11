package com.teamon5.livepick.product.application.port.in;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OrderInventory {

  record Item(UUID orderItemUuid, UUID optionUuid, int quantity) {}

  record Reservation(UUID orderId, String status, Instant expiresAt) {}

  Reservation reserve(UUID orderId, Instant expiresAt, List<Item> items);

  void paid(UUID orderId);

  void canceled(UUID orderId, boolean wasPaid);

  record CanceledItem(UUID orderItemUuid, int quantity) {}

  void cancelItems(UUID orderId, boolean wasPaid, boolean full, List<CanceledItem> items);

  void expire(UUID orderId);
}

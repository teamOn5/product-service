package com.teamon5.livepick.product.application.port.out;

import com.teamon5.livepick.product.application.port.in.OrderInventory.Item;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OrderInventoryStore {

  enum State {
    NEW, RESERVED, CONFIRMED, RELEASED, RESTORED, PAYMENT_REJECTED
  }

  record Line(UUID orderItemUuid, UUID optionUuid, int quantity, UUID deductionId, boolean restored) {

    public Line(UUID orderItemUuid, UUID optionUuid, int quantity, UUID deductionId) {
      this(orderItemUuid, optionUuid, quantity, deductionId, false);
    }
  }

  record Order(long id, UUID orderId, State state, Instant expiresAt, List<Line> lines) {}

  Order lock(UUID orderId);

  UUID resolveOption(UUID productUuid, UUID optionUuid);

  List<Item> lockProducts(List<Item> items);

  void save(Order order);

  void rejectPayment(Order order);
}

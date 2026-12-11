package com.teamon5.livepick.product.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.teamon5.livepick.product.application.port.in.InventoryCommands;
import com.teamon5.livepick.product.application.port.out.OrderInventoryStore;
import com.teamon5.livepick.product.application.port.out.OrderInventoryStore.Line;
import com.teamon5.livepick.product.application.port.out.OrderInventoryStore.Order;
import com.teamon5.livepick.product.application.port.out.OrderInventoryStore.State;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderInventoryServiceTest {

  private final OrderInventoryStore store = mock(OrderInventoryStore.class);
  private final InventoryCommands inventory = mock(InventoryCommands.class);
  private final OrderInventoryService service = new OrderInventoryService(store, inventory);
  private final UUID id = UUID.randomUUID();
  private final UUID deduction = UUID.randomUUID();
  private final List<Line> lines = List.of(new Line(UUID.randomUUID(), UUID.randomUUID(), 2, deduction));

  @Test
  void paidAfterReleaseEnqueuesOnceWithoutDeductingAgain() {
    var released = new Order(1, id, State.RELEASED, Instant.EPOCH, lines);
    var rejected = new Order(1, id, State.PAYMENT_REJECTED, Instant.EPOCH, lines);
    when(store.lock(id)).thenReturn(released, rejected);
    service.paid(id);
    service.paid(id);
    verify(store).save(rejected);
    verify(store).rejectPayment(released);
    verifyNoInteractions(inventory);
  }

  @Test
  void duplicatePaidCancellationRestoresOnce() {
    var confirmed = new Order(1, id, State.CONFIRMED, Instant.EPOCH, lines);
    var restored = new Order(1, id, State.RESTORED, Instant.EPOCH, lines);
    when(store.lock(id)).thenReturn(confirmed, restored);
    service.canceled(id, true);
    service.canceled(id, true);
    verify(inventory, times(1)).restore(org.mockito.ArgumentMatchers.any(),
        org.mockito.ArgumentMatchers.eq(deduction), org.mockito.ArgumentMatchers.eq(2));
    verify(store).save(restored);
  }
}

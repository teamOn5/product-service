package com.teamon5.livepick.product.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamon5.livepick.product.application.port.out.InventoryMovementStore;
import com.teamon5.livepick.product.application.port.out.InventoryMovementStore.Receipt;
import com.teamon5.livepick.product.application.port.out.InventoryMovementStore.Stock;
import com.teamon5.livepick.product.domain.ProductFailure;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InventoryCommandServiceTest {

  private final InventoryMovementStore store = mock(InventoryMovementStore.class);
  private final InventoryCommandService service = new InventoryCommandService(store);
  private final UUID option = UUID.randomUUID();
  private final UUID request = UUID.randomUUID();
  private final UUID orderItem = UUID.randomUUID();

  @Test
  void retriesReturnTheOriginalBalanceWithoutAnotherWrite() {
    when(store.receipt(request)).thenReturn(Optional.of(new Receipt(option, orderItem, -2, 10)));
    assertThat(service.deduct(request, orderItem, option, 2).quantityAfter()).isEqualTo(10);
    verify(store).receipt(request);
    verifyNoMoreInteractions(store);
  }

  @Test
  void refusesRestorationBeyondTheRemainingDeduction() {
    UUID deduction = UUID.randomUUID();
    when(store.receipt(deduction)).thenReturn(Optional.of(new Receipt(option, orderItem, -2, 10)));
    when(store.lockStock(option)).thenReturn(new Stock(option, 1, 2, 3, false, 11));
    when(store.restoredQuantity(deduction)).thenReturn(1L);
    assertThatThrownBy(() -> service.restore(request, deduction, 2))
        .isInstanceOf(ProductFailure.class).hasMessage("RESTORE_LIMIT");
  }
}

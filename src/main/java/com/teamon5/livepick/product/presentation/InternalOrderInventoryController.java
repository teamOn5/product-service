package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.port.in.OrderInventory;
import com.teamon5.livepick.product.application.port.in.OrderInventory.Reservation;
import com.teamon5.livepick.product.presentation.request.StockQuantity;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "livepick.inventory.order-events.enabled", havingValue = "true")
@RequiredArgsConstructor

class InternalOrderInventoryController {

  private final OrderInventory inventory;

  record ReserveRequest(@NotNull Instant expiresAt,
                        @NotEmpty @Size(max = 100) List<@NotNull @Valid Line> items) {}

  record Line(@NotNull UUID orderItemUuid, @NotNull UUID optionUuid,
              @StockQuantity @NotNull @Positive Integer quantity) {}

  record StockRequest(@NotNull UUID orderUuid,
                      @NotEmpty @Size(max = 100) List<@NotNull @Valid StockLine> items) {}

  record StockLine(@NotNull UUID productUuid, UUID optionCombinationUuid,
                   @StockQuantity @NotNull @Positive Integer quantity) {}

  record ReleaseRequest(@NotNull UUID orderUuid) {}

  @PostMapping("/internal/stocks/reserve")
  public void reserveStock(@Valid @RequestBody StockRequest request) {
    inventory.reserveStock(request.orderUuid(), request.items().stream()
        .map(item -> new OrderInventory.StockItem(item.productUuid(), item.optionCombinationUuid(),
            item.quantity())).toList());
  }

  @PostMapping("/internal/stocks/release")
  public void releaseStock(@Valid @RequestBody ReleaseRequest request) {
    inventory.canceled(request.orderUuid(), false);
  }

  @PutMapping("/internal/v1/inventory/reservations/{orderId}")
  @Operation(summary = "주문 재고 예약", description = "expiresAt은 주문의 예약 만료 시각입니다.")
  public Reservation reserve(@PathVariable UUID orderId, @Valid @RequestBody ReserveRequest request) {
    return inventory.reserve(orderId, request.expiresAt(), request.items().stream()
        .map(line -> new OrderInventory.Item(line.orderItemUuid(), line.optionUuid(), line.quantity()))
        .toList());
  }

  @PostMapping("/internal/v1/inventory/reservations/{orderId}/releases")
  @Operation(summary = "결제 전 주문 재고 예약 해제")
  public void release(@PathVariable UUID orderId) {
    inventory.canceled(orderId, false);
  }
}

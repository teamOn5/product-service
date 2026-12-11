package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.port.in.InventoryCommands;
import com.teamon5.livepick.product.application.port.in.InventoryCommands.Result;
import com.teamon5.livepick.product.presentation.request.StockQuantity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/v1/inventory")
@Tag(name = "내부 주문 재고", description = "내부 주문 서비스가 호출합니다. 재시도 시 같은 requestId를 사용합니다.")
public class InternalInventoryController {

  private final InventoryCommands commands;

  public record DeductionRequest(@NotNull UUID requestId, @NotNull UUID orderItemUuid,
      @NotNull UUID optionUuid, @NotNull @Positive @StockQuantity Integer quantity) {}

  public record RestorationRequest(@NotNull UUID requestId,
      @NotNull @Schema(description = "원차감 응답의 deductionUuid") UUID deductionUuid,
      @NotNull @Positive @StockQuantity Integer quantity) {}

  @PostMapping("/deductions")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "주문 항목 재고 차감", description = "판매 가능 수량이 부족하면 전체 요청이 실패합니다.")
  public Result deduct(@Valid @RequestBody DeductionRequest request) {
    return commands.deduct(request.requestId(), request.orderItemUuid(), request.optionUuid(),
        request.quantity());
  }

  @PostMapping("/restorations")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "원차감 재고 복구", description = "이미 복구된 수량을 제외한 범위에서 부분 복구합니다.")
  public Result restore(@Valid @RequestBody RestorationRequest request) {
    return commands.restore(request.requestId(), request.deductionUuid(), request.quantity());
  }
}

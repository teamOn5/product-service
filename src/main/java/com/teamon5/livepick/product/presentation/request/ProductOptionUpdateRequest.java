package com.teamon5.livepick.product.presentation.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;

public record ProductOptionUpdateRequest(
    @Min(0) Long additionalPrice, @StockQuantity @Min(0) Integer stockQuantity) {

  @AssertTrue(message = "추가금 또는 재고 수량을 입력해 주세요.")
  public boolean isChangeRequested() {
    return additionalPrice != null || stockQuantity != null;
  }
}

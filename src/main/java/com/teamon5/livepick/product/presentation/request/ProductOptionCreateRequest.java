package com.teamon5.livepick.product.presentation.request;

import com.teamon5.livepick.product.application.ProductContents.Option;
import com.teamon5.livepick.product.presentation.request.ProductOptionRequest.OptionValueRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record ProductOptionCreateRequest(
    @NotNull List<@Valid @NotNull OptionValueRequest> values,
    @Min(0) Long additionalPrice) {

  public Option toOption() {
    return new ProductOptionRequest(null, values, additionalPrice, 0, null).toOption();
  }
}

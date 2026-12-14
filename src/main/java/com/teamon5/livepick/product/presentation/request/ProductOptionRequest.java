package com.teamon5.livepick.product.presentation.request;

import com.teamon5.livepick.product.application.ProductContents.Option;
import com.teamon5.livepick.product.application.ProductContents.Selection;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record ProductOptionRequest(
    UUID combinationUuid,
    @NotNull List<@NotNull @Valid OptionValueRequest> values,
    @Min(0) Long additionalPrice,
    @NotNull @Min(0) @StockQuantity Integer stockQuantity,
    @StockQuantity @Min(0) Integer expectedQuantity) {

  Option toOption() {
    return new Option(combinationUuid, values.stream().map(OptionValueRequest::toSelection).toList(),
        additionalPrice == null ? 0 : additionalPrice, stockQuantity, expectedQuantity);
  }

  public record OptionValueRequest(
      @NotBlank @Size(max = 100) String name, @NotBlank @Size(max = 100) String value) {

    Selection toSelection() {
      return new Selection(name.strip(), value.strip());
    }
  }
}

package com.teamon5.livepick.product.presentation.request;

import com.teamon5.livepick.product.application.ProductCatalog.Query;
import com.teamon5.livepick.product.application.ProductCatalog.Sort;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record SellerProductListRequest(
    @Min(0) @Schema(defaultValue = "0") Integer page,
    @Min(1) @Max(100) @Schema(defaultValue = "20") Integer size) {

  public SellerProductListRequest {
    page = page == null ? 0 : page;
    size = size == null ? 20 : size;
  }

  public Query toQuery() {
    return new Query(page, size, null, null, null, null, null, Sort.NEWEST);
  }
}

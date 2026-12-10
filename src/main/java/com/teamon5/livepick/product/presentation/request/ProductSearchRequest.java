package com.teamon5.livepick.product.presentation.request;

import com.teamon5.livepick.product.application.ProductCatalog.Query;
import com.teamon5.livepick.product.application.ProductCatalog.Sort;
import com.teamon5.livepick.product.domain.ProductRegistration.SaleStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ProductSearchRequest(
    @Min(0) @Schema(defaultValue = "0") Integer page,
    @Min(1) @Max(100) @Schema(defaultValue = "20") Integer size,
    @Size(max = 100) String keyword,
    UUID categoryUuid,
    SaleStatus status,
    @Min(0) Long minPrice,
    @Min(0) Long maxPrice,
    @Schema(defaultValue = "NEWEST") Sort sort) {

  public ProductSearchRequest {
    page = page == null ? 0 : page;
    size = size == null ? 20 : size;
    sort = sort == null ? Sort.NEWEST : sort;
  }

  @AssertTrue(message = "최소가가 최대가보다 클 수 없습니다.")
  @Schema(hidden = true)
  public boolean isPriceRangeValid() {
    return minPrice == null || maxPrice == null || minPrice <= maxPrice;
  }

  public Query toQuery() {
    return new Query(page, size, keyword, categoryUuid, status, minPrice, maxPrice, sort);
  }
}

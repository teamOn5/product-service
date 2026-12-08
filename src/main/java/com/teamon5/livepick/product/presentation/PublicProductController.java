package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.ManageProducts;
import com.teamon5.livepick.product.domain.ProductRegistration.SaleStatus;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Query;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Sort;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Summary;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/products")
@ConditionalOnProperty(prefix = "livepick.product.registration", name = "enabled")
public class PublicProductController {

  private final ManageProducts manageProducts;

  public PublicProductController(ManageProducts manageProducts) {
    this.manageProducts = manageProducts;
  }

  @GetMapping
  public ProductPageResponse getProducts(
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
      @RequestParam(required = false) @Size(max = 100) String keyword,
      @RequestParam(required = false) UUID categoryUuid,
      @RequestParam(required = false) SaleStatus status,
      @RequestParam(required = false) @Min(0) Long minPrice,
      @RequestParam(required = false) @Min(0) Long maxPrice,
      @RequestParam(defaultValue = "NEWEST") Sort sort) {
    if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "최소가가 최대가보다 클 수 없습니다.");
    }
    var result = manageProducts.listPublic(
        new Query(page, size, keyword, categoryUuid, status, minPrice, maxPrice, sort));
    long totalPages = result.totalElements() / result.size()
        + (result.totalElements() % result.size() == 0 ? 0 : 1);
    return new ProductPageResponse(result.content().stream().map(ProductResponse::from).toList(),
        result.page(), result.size(), result.totalElements(), totalPages);
  }

  @GetMapping("/{productUuid}")
  public ProductDetailResponse getProduct(@PathVariable UUID productUuid) {
    var detail = manageProducts.getPublic(productUuid);
    return new ProductDetailResponse(ProductResponse.from(detail.product()),
        detail.productDescription());
  }

  public record ProductResponse(
      UUID productUuid, UUID shopUuid, UUID categoryUuid, String productName, long regularPrice,
      Long salePrice, String saleStatus) {

    static ProductResponse from(Summary product) {
      return new ProductResponse(product.productUuid(), product.shopUuid(), product.categoryUuid(),
          product.productName(), product.regularPrice(), product.salePrice(), product.saleStatus());
    }
  }

  public record ProductDetailResponse(ProductResponse product, String productDescription) {}

  public record ProductPageResponse(
      List<ProductResponse> content, int page, int size, long totalElements, long totalPages) {}
}

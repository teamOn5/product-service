package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.ProductCatalog;
import com.teamon5.livepick.product.application.ProductContents;
import com.teamon5.livepick.product.application.ProductCatalog.Summary;
import com.teamon5.livepick.product.presentation.request.ProductSearchRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "공개 상품", description = "일반 사용자가 공개 상품을 검색하고 상세 정보를 조회합니다.")
@RequestMapping("/api/v1/products")
public class PublicProductController {

  private final ProductCatalog catalog;

  public PublicProductController(ProductCatalog catalog) {
    this.catalog = catalog;
  }

  @GetMapping
  @Operation(summary = "공개 상품 목록 검색")
  public ProductPageResponse getProducts(
      @Valid @ModelAttribute @ParameterObject ProductSearchRequest request) {
    var result = catalog.listPublic(request.toQuery());
    long totalPages = result.totalElements() / result.size()
        + (result.totalElements() % result.size() == 0 ? 0 : 1);
    return new ProductPageResponse(result.content().stream().map(ProductResponse::from).toList(),
        result.page(), result.size(), result.totalElements(), totalPages);
  }

  @GetMapping("/{productUuid}")
  @Operation(summary = "공개 상품 상세 조회")
  public ProductDetailResponse getProduct(@PathVariable UUID productUuid) {
    var detail = catalog.getPublic(productUuid);
    return new ProductDetailResponse(ProductResponse.from(detail.product()),
        detail.productDescription(), detail.detailContent());
  }

  public record ProductResponse(
      UUID productUuid, UUID shopUuid, UUID categoryUuid, String productName, long regularPrice,
      Long salePrice, String saleStatus, ProductContents contents) {

    static ProductResponse from(Summary product) {
      return new ProductResponse(product.productUuid(), product.shopUuid(), product.categoryUuid(),
          product.productName(), product.regularPrice(), product.salePrice(), product.saleStatus(),
          product.contents());
    }
  }

  public record ProductDetailResponse(
      ProductResponse product, String productDescription, String detailContent) {}

  public record ProductPageResponse(
      List<ProductResponse> content, int page, int size, long totalElements, long totalPages) {}
}

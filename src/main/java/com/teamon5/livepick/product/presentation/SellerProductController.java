package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.ManageProducts;
import com.teamon5.livepick.product.application.ManageProducts.Rejected;
import com.teamon5.livepick.product.application.ProductCatalog.Detail;
import com.teamon5.livepick.product.application.ProductCatalog.Page;
import com.teamon5.livepick.product.presentation.request.ProductCreateRequest;
import com.teamon5.livepick.product.presentation.request.ProductUpdateRequest;
import com.teamon5.livepick.product.presentation.request.SellerProductListRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Tag(name = "판매자 상품", description = "판매자가 소유한 쇼핑몰의 상품을 관리합니다.")
@RequestMapping("/api/v1/seller/shops/{shopUuid}/products")
@SecurityRequirement(name = "accessToken")
public class SellerProductController {

  private final ManageProducts manageProducts;

  public SellerProductController(ManageProducts manageProducts) {
    this.manageProducts = manageProducts;
  }

  @PostMapping
  @Operation(summary = "상품 등록")
  public ResponseEntity<Response> createProduct(
      @PathVariable UUID shopUuid,
      @Parameter(hidden = true) @RequestHeader(value = "X-Account-Id", required = false) UUID accountId,
      @Valid @RequestBody ProductCreateRequest request) {
    UUID productUuid =
        manageProducts.createProduct(requireAccountId(accountId), shopUuid, request.toRegistration(),
            request.toContents());
    return ResponseEntity.created(URI.create(
        "/api/v1/seller/shops/" + shopUuid + "/products/" + productUuid))
        .body(new Response(productUuid));
  }

  @GetMapping
  @Operation(summary = "판매자 상품 목록 조회")
  public Page getProducts(
      @PathVariable UUID shopUuid,
      @Parameter(hidden = true) @RequestHeader(value = "X-Account-Id", required = false) UUID accountId,
      @Valid @ModelAttribute @ParameterObject SellerProductListRequest request) {
    return manageProducts.listSeller(requireAccountId(accountId), shopUuid, request.toQuery());
  }

  @GetMapping("/{productUuid}")
  @Operation(summary = "판매자 상품 상세 조회")
  public Detail getProduct(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @Parameter(hidden = true) @RequestHeader(value = "X-Account-Id", required = false) UUID accountId) {
    return manageProducts.getSeller(requireAccountId(accountId), shopUuid, productUuid);
  }

  @PatchMapping("/{productUuid}")
  @Operation(summary = "상품 부분 수정")
  public Detail updateProduct(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @Parameter(hidden = true) @RequestHeader(value = "X-Account-Id", required = false) UUID accountId,
      @Valid @RequestBody ProductUpdateRequest request) {
    return manageProducts.update(requireAccountId(accountId), shopUuid, productUuid, request.toPatch(),
        request.toContents());
  }

  @DeleteMapping("/{productUuid}")
  @Operation(summary = "상품 논리 삭제")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteProduct(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @Parameter(hidden = true) @RequestHeader(value = "X-Account-Id", required = false) UUID accountId) {
    manageProducts.delete(requireAccountId(accountId), shopUuid, productUuid);
  }

  @ExceptionHandler(IllegalArgumentException.class)
  ProblemDetail invalidRequest(IllegalArgumentException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
  }

  @ExceptionHandler(Rejected.class)
  ProblemDetail rejectedRequest(Rejected ex) {
    return switch (ex.reason()) {
      case SHOP_ACCESS_DENIED -> ProblemDetail.forStatusAndDetail(
          HttpStatus.FORBIDDEN, "이 쇼핑몰의 상품을 관리할 권한이 없습니다.");
      case CATEGORY_UNAVAILABLE -> ProblemDetail.forStatusAndDetail(
          HttpStatus.BAD_REQUEST, "선택할 수 없는 카테고리입니다.");
      case REFERENCE_SERVICE_UNAVAILABLE -> ProblemDetail.forStatusAndDetail(
          HttpStatus.SERVICE_UNAVAILABLE, "쇼핑몰 또는 카테고리 정보를 확인할 수 없습니다.");
    };
  }

  private static UUID requireAccountId(UUID accountId) {
    if (accountId == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "판매자 인증이 필요합니다.");
    }
    return accountId;
  }

  public record Response(UUID productId) {}
}

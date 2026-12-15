package com.teamon5.livepick.product.presentation;

import com.msa.common.auth.AuthContextHolder;
import com.teamon5.livepick.product.application.ManageProducts;
import com.teamon5.livepick.product.application.ProductCatalog.Detail;
import com.teamon5.livepick.product.application.ProductCatalog.Page;
import com.teamon5.livepick.product.application.ProductMediaService;
import com.teamon5.livepick.product.presentation.request.ProductCreateRequest;
import com.teamon5.livepick.product.presentation.request.ProductUpdateRequest;
import com.teamon5.livepick.product.presentation.request.SellerProductListRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "판매자 상품", description = "판매자가 소유한 쇼핑몰의 상품을 관리합니다.")
@RequestMapping("/api/v1/seller/shops/{shopUuid}/products")
@SecurityRequirement(name = "accessToken")
public class SellerProductController {

  private final ManageProducts manageProducts;

  private final ProductMediaService media;

  public SellerProductController(ManageProducts manageProducts, ProductMediaService media) {
    this.manageProducts = manageProducts;
    this.media = media;
  }

  @PostMapping
  @Operation(summary = "상품 등록")
  public ResponseEntity<Response> createProduct(
      @PathVariable UUID shopUuid,
      @Valid @RequestBody ProductCreateRequest request) {
    UUID actor = AuthContextHolder.require().accountId();
    UUID productUuid = manageProducts.createProduct(actor, shopUuid, request.toRegistration(),
        request.toContents(id -> media.resolve(actor, shopUuid, id)));
    return ResponseEntity.created(URI.create(
        "/api/v1/seller/shops/" + shopUuid + "/products/" + productUuid))
        .body(new Response(productUuid));
  }

  @GetMapping
  @Operation(summary = "판매자 상품 목록 조회")
  public Page getProducts(
      @PathVariable UUID shopUuid,
      @Valid @ModelAttribute @ParameterObject SellerProductListRequest request) {
    return manageProducts.listSeller(AuthContextHolder.require().accountId(), shopUuid, request.toQuery());
  }

  @GetMapping("/{productUuid}")
  @Operation(summary = "판매자 상품 상세 조회")
  public Detail getProduct(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid) {
    return manageProducts.getSeller(AuthContextHolder.require().accountId(), shopUuid, productUuid);
  }

  @PatchMapping("/{productUuid}")
  @Operation(summary = "상품 부분 수정")
  public Detail updateProduct(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @Valid @RequestBody ProductUpdateRequest request) {
    UUID actor = AuthContextHolder.require().accountId();
    return manageProducts.update(actor, shopUuid, productUuid, request.toPatch(),
        request.toContents(id -> media.resolve(actor, shopUuid, id)));
  }

  @DeleteMapping("/{productUuid}")
  @Operation(summary = "상품 논리 삭제")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteProduct(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid) {
    manageProducts.delete(AuthContextHolder.require().accountId(), shopUuid, productUuid);
  }

  public record Response(UUID productId) {}
}

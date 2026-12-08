package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.ManageProducts;
import com.teamon5.livepick.product.application.ManageProducts.Patch;
import com.teamon5.livepick.product.application.ProductRegistrationStore;
import com.teamon5.livepick.product.application.RegisterProduct;
import com.teamon5.livepick.product.domain.ProductRegistration;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Detail;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Page;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Query;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Sort;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/api/v1/seller/shops/{shopUuid}/products", "/api/product/shops/{shopUuid}/products"})
@ConditionalOnProperty(prefix = "livepick.product.registration", name = "enabled")
public class SellerProductController {

  private static final String USER_UUID_HEADER = "USER_UUID_HEADER";
  private final RegisterProduct registerProduct;
  private final ManageProducts manageProducts;

  public SellerProductController(RegisterProduct registerProduct, ManageProducts manageProducts) {
    this.registerProduct = registerProduct;
    this.manageProducts = manageProducts;
  }

  @PostMapping
  public ResponseEntity<Response> createProduct(
      @PathVariable UUID shopUuid,
      @RequestHeader("Idempotency-Key") String requestKey,
      @RequestHeader(value = USER_UUID_HEADER, required = false) String userUuid,
      @RequestBody Request request) {
    UUID sellerId = sellerId(userUuid);
    try {
      if (request.regularPrice() == null) {
        throw new IllegalArgumentException("상품 정가를 입력해 주세요.");
      }
      if (request.saleStatus() == ProductRegistration.SaleStatus.DRAFT) {
        throw new IllegalArgumentException("판매 상태를 선택해 주세요.");
      }
      ProductRegistration product = new ProductRegistration(
          request.categoryId(), request.productName(), request.productDescription(),
          request.regularPrice(), request.salePrice(), request.saleStatus());
      UUID productUuid = registerProduct.execute(sellerId, shopUuid, requestKey, product);
      return ResponseEntity.created(URI.create(
          "/api/v1/seller/shops/" + shopUuid + "/products/" + productUuid))
          .body(new Response(productUuid));
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
    } catch (ProductRegistrationStore.Rejected ex) {
      throw rejection(ex);
    }
  }

  @GetMapping
  public Page getProducts(
      @PathVariable UUID shopUuid,
      @RequestHeader(value = USER_UUID_HEADER, required = false) String userUuid,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    try {
      return manageProducts.listSeller(sellerId(userUuid), shopUuid,
          new Query(page, size, null, null, null, null, null, Sort.NEWEST));
    } catch (ProductRegistrationStore.Rejected ex) {
      throw rejection(ex);
    }
  }

  @GetMapping("/{productUuid}")
  public Detail getProduct(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @RequestHeader(value = USER_UUID_HEADER, required = false) String userUuid) {
    try {
      return manageProducts.getSeller(sellerId(userUuid), shopUuid, productUuid);
    } catch (ProductRegistrationStore.Rejected ex) {
      throw rejection(ex);
    }
  }

  @PatchMapping("/{productUuid}")
  public Detail updateProduct(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @RequestHeader(value = USER_UUID_HEADER, required = false) String userUuid,
      @RequestBody Patch request) {
    try {
      return manageProducts.update(sellerId(userUuid), shopUuid, productUuid, request);
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
    } catch (ProductRegistrationStore.Rejected ex) {
      throw rejection(ex);
    }
  }

  @DeleteMapping("/{productUuid}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteProduct(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @RequestHeader(value = USER_UUID_HEADER, required = false) String userUuid) {
    try {
      manageProducts.delete(sellerId(userUuid), shopUuid, productUuid);
    } catch (ProductRegistrationStore.Rejected ex) {
      throw rejection(ex);
    }
  }

  private static ResponseStatusException rejection(ProductRegistrationStore.Rejected ex) {
    return switch (ex.reason()) {
        case SHOP_ACCESS_DENIED ->
            new ResponseStatusException(HttpStatus.FORBIDDEN, "상품을 등록할 권한이 없습니다.");
        case CATEGORY_UNAVAILABLE ->
            new ResponseStatusException(HttpStatus.BAD_REQUEST, "선택할 수 없는 카테고리입니다.");
        case REQUEST_KEY_REUSED ->
            new ResponseStatusException(HttpStatus.CONFLICT, "이미 다른 등록에 사용한 요청 키입니다.");
        case REFERENCE_SERVICE_UNAVAILABLE ->
            new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "쇼핑몰 또는 카테고리 정보를 확인할 수 없습니다. 잠시 후 다시 시도해 주세요.", ex);
    };
  }

  private static UUID sellerId(String userUuid) {
    if (userUuid != null) {
      try {
        UUID uuid = UUID.fromString(userUuid);
        if (uuid.toString().equalsIgnoreCase(userUuid)) {
          return uuid;
        }
      } catch (IllegalArgumentException ex) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "판매자 인증이 필요합니다.", ex);
      }
    }
    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "판매자 인증이 필요합니다.");
  }

  public record Request(
      UUID categoryId,
      String productName,
      String productDescription,
      Long regularPrice,
      Long salePrice,
      ProductRegistration.SaleStatus saleStatus) {}

  public record Response(UUID productId) {}
}

package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.ProductRegistrationStore;
import com.teamon5.livepick.product.application.RegisterProduct;
import com.teamon5.livepick.product.domain.ProductRegistration;
import java.security.Principal;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/product/shops/{shopId}/products")
@ConditionalOnProperty(prefix = "livepick.product.registration", name = "enabled")
public class ProductRegistrationController {
  private final RegisterProduct registerProduct;

  public ProductRegistrationController(RegisterProduct registerProduct) {
    this.registerProduct = registerProduct;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Response register(
      @PathVariable UUID shopId,
      @RequestHeader("Idempotency-Key") String requestKey,
      @RequestBody Request request,
      Principal principal) {
    UUID sellerId = sellerId(principal);
    try {
      if (request.regularPrice() == null) {
        throw new IllegalArgumentException("상품 정가를 입력해 주세요.");
      }
      ProductRegistration product = new ProductRegistration(
          request.categoryId(), request.productName(), request.productDescription(),
          request.regularPrice(), request.salePrice(), request.saleStatus());
      return new Response(registerProduct.execute(sellerId, shopId, requestKey, product));
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
    } catch (ProductRegistrationStore.Rejected ex) {
      throw switch (ex.reason()) {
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
  }

  private static UUID sellerId(Principal principal) {
    if (principal != null && principal.getName() != null) {
      try {
        return UUID.fromString(principal.getName());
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

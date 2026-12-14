package com.teamon5.livepick.cart.presentation;

import com.teamon5.livepick.cart.application.CartResponse;
import com.teamon5.livepick.cart.application.CartResponse.Coupons;
import com.teamon5.livepick.cart.application.CartResponse.Item;
import com.teamon5.livepick.cart.application.CartResponse.Options;
import com.teamon5.livepick.cart.application.CartService;
import com.teamon5.livepick.cart.domain.CartFailure;
import com.teamon5.livepick.cart.domain.CartFailure.Code;
import com.teamon5.livepick.cart.presentation.request.CartRequests.AddItemRequest;
import com.teamon5.livepick.cart.presentation.request.CartRequests.CouponRequest;
import com.teamon5.livepick.cart.presentation.request.CartRequests.DeleteItemsRequest;
import com.teamon5.livepick.cart.presentation.request.CartRequests.SelectionRequest;
import com.teamon5.livepick.cart.presentation.request.CartRequests.UpdateItemRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cart")
@Tag(name = "장바구니")
@SecurityRequirement(name = "accessToken")
@RequiredArgsConstructor
public class CartController {

  private final CartService cart;

  @ModelAttribute("cartAccount")
  UUID account(@RequestHeader(value = "X-Account-Id", required = false) UUID accountId) {
    if (accountId == null) {
      throw new CartFailure(Code.UNAUTHENTICATED);
    }
    return accountId;
  }

  @GetMapping
  @Operation(summary = "쇼핑몰별 장바구니와 예상 금액 조회")
  public CartResponse getCart(
      @Parameter(hidden = true) @ModelAttribute(value = "cartAccount", binding = false) UUID user,
      @Parameter(hidden = true)
      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
    return cart.getCart(user, authorization);
  }

  @PostMapping("/items")
  @Operation(summary = "상품 옵션 담기")
  @ApiResponse(responseCode = "201", description = "새 장바구니 항목을 생성했습니다.")
  @ApiResponse(responseCode = "200", description = "기존 장바구니 항목에 수량을 합산했습니다.")
  public ResponseEntity<Item> addItem(
      @Parameter(hidden = true) @ModelAttribute(value = "cartAccount", binding = false) UUID user,
      @Valid @RequestBody AddItemRequest request) {
    var result = cart.addItem(user, request.optionCombinationId(), request.quantity());
    return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
        .body(result.item());
  }

  @PatchMapping("/items/{cartItemId}")
  @Operation(summary = "장바구니 항목의 절대 수량 또는 판매 옵션 변경")
  public Item updateItem(
      @Parameter(hidden = true) @ModelAttribute(value = "cartAccount", binding = false) UUID user,
      @PathVariable UUID cartItemId, @Valid @RequestBody UpdateItemRequest request) {
    return cart.updateItem(user, cartItemId, request.quantity(), request.optionCombinationId());
  }

  @GetMapping("/items/{cartItemId}/options")
  @Operation(summary = "장바구니 항목의 상품 옵션 목록 조회")
  public Options getOptions(
      @Parameter(hidden = true) @ModelAttribute(value = "cartAccount", binding = false) UUID user,
      @PathVariable UUID cartItemId) {
    return cart.getOptions(user, cartItemId);
  }

  @PutMapping("/selection")
  @Operation(summary = "항목·쇼핑몰·전체의 구매 선택 상태 변경")
  public CartResponse select(
      @Parameter(hidden = true) @ModelAttribute(value = "cartAccount", binding = false) UUID user,
      @Parameter(hidden = true)
      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
      @Valid @RequestBody SelectionRequest request) {
    return cart.select(user, request.scope(), request.selected(), request.itemIds(),
        request.cartShopId(), authorization);
  }

  @DeleteMapping("/items/{cartItemId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "장바구니 항목 한 건 삭제")
  public void deleteItem(
      @Parameter(hidden = true) @ModelAttribute(value = "cartAccount", binding = false) UUID user,
      @PathVariable UUID cartItemId) {
    cart.deleteItems(user, List.of(cartItemId));
  }

  @PostMapping("/items/bulk-delete")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "지정한 장바구니 항목 일괄 삭제")
  public void deleteItems(
      @Parameter(hidden = true) @ModelAttribute(value = "cartAccount", binding = false) UUID user,
      @Valid @RequestBody DeleteItemsRequest request) {
    cart.deleteItems(user, request.itemIds());
  }

  @DeleteMapping("/items/sold-out")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "현재 품절 상태인 항목 일괄 삭제")
  public void deleteSoldOut(
      @Parameter(hidden = true) @ModelAttribute(value = "cartAccount", binding = false) UUID user) {
    cart.deleteSoldOut(user);
  }

  @GetMapping("/shops/{cartShopId}/coupons")
  @Operation(summary = "쇼핑몰별 보유·적용 가능 쿠폰 조회")
  public Coupons getCoupons(
      @Parameter(hidden = true) @ModelAttribute(value = "cartAccount", binding = false) UUID user,
      @Parameter(hidden = true)
      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
      @PathVariable UUID cartShopId) {
    return cart.getCoupons(user, cartShopId, authorization);
  }

  @PutMapping("/shops/{cartShopId}/coupon")
  @Operation(summary = "쇼핑몰별 쿠폰 수동 선택·자동 적용·해제")
  public CartResponse chooseCoupon(
      @Parameter(hidden = true) @ModelAttribute(value = "cartAccount", binding = false) UUID user,
      @Parameter(hidden = true)
      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
      @PathVariable UUID cartShopId, @Valid @RequestBody CouponRequest request) {
    return cart.chooseCoupon(
        user, cartShopId, request.mode(), request.userCouponId(), authorization);
  }
}

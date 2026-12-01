package com.teamon5.livepick.cart.presentation;

import com.teamon5.livepick.cart.application.CartService;
import com.teamon5.livepick.cart.application.CartService.AddResult;
import com.teamon5.livepick.cart.application.CartService.CartError;
import com.teamon5.livepick.cart.application.CartService.CartView;
import com.teamon5.livepick.cart.application.CartService.CouponList;
import com.teamon5.livepick.cart.application.CartService.ItemView;
import com.teamon5.livepick.cart.application.CartService.Mode;
import com.teamon5.livepick.cart.application.CartService.Options;
import com.teamon5.livepick.cart.application.CartService.Scope;
import com.teamon5.livepick.cart.infrastructure.CartCheckoutClient;
import com.teamon5.livepick.cart.infrastructure.CartCheckoutClient.CheckoutResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@RequiredArgsConstructor
public class CartController {
  public record AddRequest(
      @NotNull UUID optionCombinationId, @NotNull @Positive Integer quantity) {}

  public record ChangeRequest(UUID optionCombinationId, @Positive Integer quantity) {}

  public record ItemIds(@NotEmpty List<@NotNull UUID> itemIds) {}

  public record SelectionRequest(
      @NotNull Scope scope,
      @NotNull Boolean selected,
      List<@NotNull UUID> itemIds,
      UUID cartShopId) {}

  public record CouponRequest(@NotNull Mode mode, String userCouponId) {}

  public record ErrorBody(String code, String message, String requestId) {}

  private final CartService carts;
  private final CartCheckoutClient checkout;

  @GetMapping("/api/v1/cart")
  public CartView get(Principal principal) {
    return carts.get(user(principal));
  }

  @PostMapping("/api/v1/cart/items")
  public ResponseEntity<ItemView> add(Principal principal, @Valid @RequestBody AddRequest body) {
    AddResult result = carts.add(user(principal), body.optionCombinationId(), body.quantity());
    return ResponseEntity.status(result.created() ? 201 : 200).body(result.item());
  }

  @PatchMapping("/api/v1/cart/items/{cartItemId}")
  public ItemView change(
      Principal principal, @PathVariable UUID cartItemId, @Valid @RequestBody ChangeRequest body) {
    return carts.change(user(principal), cartItemId, body.optionCombinationId(), body.quantity());
  }

  @GetMapping("/api/v1/cart/items/{cartItemId}/options")
  public Options options(Principal principal, @PathVariable UUID cartItemId) {
    return carts.options(user(principal), cartItemId);
  }

  @DeleteMapping("/api/v1/cart/items/{cartItemId}")
  public ResponseEntity<Void> delete(Principal principal, @PathVariable UUID cartItemId) {
    carts.delete(user(principal), List.of(cartItemId));
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/api/v1/cart/items/bulk-delete")
  public ResponseEntity<Void> delete(Principal principal, @Valid @RequestBody ItemIds body) {
    carts.delete(user(principal), body.itemIds());
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping("/api/v1/cart/items/sold-out")
  public ResponseEntity<Void> deleteSoldOut(Principal principal) {
    carts.deleteSoldOut(user(principal));
    return ResponseEntity.noContent().build();
  }

  @PutMapping("/api/v1/cart/selection")
  public CartView select(Principal principal, @Valid @RequestBody SelectionRequest body) {
    return carts.select(
        user(principal), body.scope(), body.selected(), body.itemIds(), body.cartShopId());
  }

  @GetMapping("/api/v1/cart/shops/{cartShopId}/coupons")
  public CouponList coupons(Principal principal, @PathVariable UUID cartShopId) {
    return carts.coupons(user(principal), cartShopId);
  }

  @PutMapping("/api/v1/cart/shops/{cartShopId}/coupon")
  public CartView coupon(
      Principal principal, @PathVariable UUID cartShopId, @Valid @RequestBody CouponRequest body) {
    return carts.selectCoupon(user(principal), cartShopId, body.mode(), body.userCouponId());
  }

  @PostMapping("/api/v1/orders/checkout")
  public CheckoutResult checkout(
      Principal principal,
      @RequestHeader("Authorization") String authorization,
      @Valid @RequestBody ItemIds body) {
    var ids = body.itemIds().stream().distinct().toList();
    carts.requireCheckoutItems(user(principal), ids);
    return checkout.preview(authorization, ids);
  }

  static String user(Principal principal) {
    try {
      if (principal != null) {
        return UUID.fromString(principal.getName()).toString();
      }
    } catch (IllegalArgumentException e) {
      throw new CartError(401, "UNAUTHENTICATED", "Token subject must be a member UUID");
    }
    throw new CartError(401, "UNAUTHENTICATED", "A member token is required");
  }

  @ExceptionHandler(CartError.class)
  public ResponseEntity<ErrorBody> cartError(CartError error, HttpServletRequest request) {
    return ResponseEntity.status(error.status)
        .body(new ErrorBody(error.code, error.getMessage(), request.getRequestId()));
  }

  @ExceptionHandler({
    MethodArgumentNotValidException.class,
    HttpMessageNotReadableException.class,
    MethodArgumentTypeMismatchException.class,
    ArithmeticException.class
  })
  public ResponseEntity<ErrorBody> invalidRequest(HttpServletRequest request) {
    return ResponseEntity.badRequest()
        .body(
            new ErrorBody(
                "INVALID_REQUEST",
                "Check the request body and path parameters",
                request.getRequestId()));
  }
}

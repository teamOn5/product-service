package com.teamon5.livepick.cart.presentation;

import com.teamon5.livepick.cart.application.CartQueryService;
import com.teamon5.livepick.cart.domain.CartReadModel.CartView;
import com.teamon5.livepick.cart.domain.CartReadModel.ShippingPolicyUnavailable;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CartQueryController {
  public record ErrorBody(String code, String message, String requestId) {}
  private final CartQueryService service;

  @GetMapping("/api/v1/cart")
  public ResponseEntity<?> get(Principal principal, HttpServletRequest request) {
    UUID member;
    try {
      member = principal == null ? null : UUID.fromString(principal.getName());
    } catch (IllegalArgumentException ex) {
      member = null;
    }
    if (member == null) {
      return ResponseEntity.status(401).body(
          new ErrorBody("UNAUTHENTICATED", "A valid member token is required", request.getRequestId()));
    }
    CartView cart = service.get(member.toString());
    return ResponseEntity.ok(cart);
  }

  @ExceptionHandler(ShippingPolicyUnavailable.class)
  public ResponseEntity<ErrorBody> shippingUnavailable(HttpServletRequest request) {
    return ResponseEntity.status(503).body(
        new ErrorBody("SHIPPING_POLICY_UNAVAILABLE", "Shipping policy is unavailable", request.getRequestId()));
  }
}

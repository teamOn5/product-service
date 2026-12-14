package com.teamon5.livepick.cart.presentation;

import com.teamon5.livepick.cart.domain.CartFailure;
import com.teamon5.livepick.cart.domain.CartFailure.Code;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = CartController.class)
class CartExceptionHandler {

  record ErrorResponse(String code, String message, String requestId) {}

  @ExceptionHandler(CartFailure.class)
  ResponseEntity<ErrorResponse> business(CartFailure failure, HttpServletRequest request) {
    return error(failure.getCode(), request);
  }

  @ExceptionHandler({MethodArgumentNotValidException.class,
      MethodArgumentTypeMismatchException.class,
      HttpMessageNotReadableException.class})
  ResponseEntity<ErrorResponse> invalid(HttpServletRequest request) {
    return error(Code.INVALID_REQUEST, request);
  }

  private ResponseEntity<ErrorResponse> error(Code code, HttpServletRequest request) {
    String id = request.getHeader("X-Request-Id");
    if (id == null || id.isBlank() || id.length() > 128) {
      id = UUID.randomUUID().toString();
    }
    return ResponseEntity.status(code.getStatus())
        .body(new ErrorResponse(code.name(), code.getMessage(), id));
  }
}

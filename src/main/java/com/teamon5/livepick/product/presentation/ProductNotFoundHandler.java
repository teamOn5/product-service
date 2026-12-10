package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.ProductCatalog.ProductNotFound;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = {SellerProductController.class, PublicProductController.class,
    InternalProductController.class})
class ProductNotFoundHandler {

  @ExceptionHandler(ProductNotFound.class)
  ProblemDetail notFound() {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다.");
  }
}

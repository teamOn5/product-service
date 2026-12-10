package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.ProductCatalog.ProductNotFound;
import com.teamon5.livepick.product.application.ManageProducts.Rejected;
import com.teamon5.livepick.product.application.ProductOptionService.OptionNotFound;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = {SellerProductController.class, PublicProductController.class,
    SellerProductOptionController.class, InternalProductController.class})
class ProductNotFoundHandler {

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

  @ExceptionHandler(OptionNotFound.class)
  ProblemDetail optionNotFound() {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "상품 옵션을 찾을 수 없습니다.");
  }

  @ExceptionHandler(ProductNotFound.class)
  ProblemDetail notFound() {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다.");
  }
}

package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.ProductCatalog.ProductNotFound;
import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.application.ProductOptionService.OptionNotFound;
import com.teamon5.livepick.product.domain.ProductInputException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Order(0)
@RestControllerAdvice(assignableTypes = {SellerProductController.class, PublicProductController.class,
    SellerProductOptionController.class, InternalProductController.class, InternalInventoryController.class,
    SellerInventoryController.class, InternalOrderInventoryController.class,
    SellerProductMediaController.class, ProductMediaController.class})
class ProductExceptionHandler {

  private ProblemDetail problem(HttpStatus status, String code, String message) {
    var detail = ProblemDetail.forStatusAndDetail(status, message);
    detail.setProperty("code", code);
    return detail;
  }

  @ExceptionHandler(ProductInputException.class)
  ProblemDetail invalidRequest(ProductInputException ex) {
    return problem(HttpStatus.BAD_REQUEST, "PRODUCT4000", ex.getMessage());
  }

  @ExceptionHandler(ProductFailure.class)
  ProblemDetail rejectedRequest(ProductFailure ex) {
    return switch (ex.reason()) {
      case MEDIA_NOT_FOUND -> problem(HttpStatus.NOT_FOUND, "PRODUCT4043", "이미지를 찾을 수 없습니다.");
      case MEDIA_UPLOAD_CONFLICT -> problem(HttpStatus.CONFLICT, "PRODUCT4097",
          "업로드가 완료되지 않았거나 만료됐습니다. 파일 형식과 크기를 확인해 주세요.");
      case MEDIA_STORAGE_UNAVAILABLE -> problem(HttpStatus.SERVICE_UNAVAILABLE, "PRODUCT5030",
          "이미지 저장소를 사용할 수 없습니다.");
      case REQUEST_CONFLICT -> problem(HttpStatus.CONFLICT, "PRODUCT4092", "이미 사용된 요청 ID입니다.");
      case NOT_FOR_SALE -> problem(HttpStatus.CONFLICT, "PRODUCT4093", "판매할 수 없는 옵션입니다.");
      case INSUFFICIENT_STOCK -> problem(HttpStatus.CONFLICT, "PRODUCT4094", "재고가 부족합니다.");
      case RESTORE_LIMIT -> problem(HttpStatus.CONFLICT, "PRODUCT4095", "복구 가능한 수량을 초과했습니다.");
      case DEDUCTION_NOT_FOUND -> problem(HttpStatus.NOT_FOUND, "PRODUCT4041", "원차감 기록이 없습니다.");
      case DUPLICATE_OPTION -> problem(HttpStatus.CONFLICT, "PRODUCT4090", "이미 등록된 옵션 조합입니다.");
      case STOCK_CONFLICT -> problem(HttpStatus.CONFLICT, "PRODUCT4091", "재고가 변경되었습니다. 다시 조회해 주세요.");
      case SHOP_ACCESS_DENIED -> ProblemDetail.forStatusAndDetail(
          HttpStatus.FORBIDDEN, "이 쇼핑몰의 상품을 관리할 권한이 없습니다.");
      case CATEGORY_UNAVAILABLE -> ProblemDetail.forStatusAndDetail(
          HttpStatus.BAD_REQUEST, "선택할 수 없는 카테고리입니다.");
      case REFERENCE_SERVICE_UNAVAILABLE -> ProblemDetail.forStatusAndDetail(
          HttpStatus.SERVICE_UNAVAILABLE, "쇼핑몰 또는 카테고리 정보를 확인할 수 없습니다.");
    };
  }

  @ExceptionHandler(com.teamon5.livepick.product.application.SellerInventoryCommands.InventoryNotFound.class)
  ProblemDetail inventoryNotFound() {
    return problem(HttpStatus.NOT_FOUND, "PRODUCT4042", "등록된 재고가 없습니다.");
  }

  @ExceptionHandler(
      com.teamon5.livepick.product.application.InternalProductQuery.OptionSelectionRequired.class)
  ProblemDetail optionSelectionRequired() {
    return problem(HttpStatus.CONFLICT, "PRODUCT4096", "조회할 상품 옵션 UUID를 지정해 주세요.");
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

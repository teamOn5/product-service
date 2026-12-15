package com.teamon5.livepick.cart.domain;

import lombok.Getter;

@Getter
public class CartFailure extends RuntimeException {

  private final Code code;

  public CartFailure(Code code) {
    super(code.message);
    this.code = code;
  }

  @Getter
  public enum Code {
    INVALID_REQUEST(400, "장바구니 요청을 확인해 주세요."),
    UNAUTHENTICATED(401, "로그인이 필요합니다."),
    RESOURCE_NOT_FOUND(404, "장바구니 항목이나 판매 옵션을 찾을 수 없습니다."),
    OUT_OF_STOCK(409, "판매 가능한 재고가 부족합니다."),
    NOT_FOR_SALE(409, "현재 판매할 수 없는 상품 또는 옵션입니다."),
    COUPON_NOT_APPLICABLE(409, "현재 선택 상품에 적용할 수 없는 쿠폰입니다."),
    COUPON_SERVICE_UNAVAILABLE(503, "쿠폰 정보를 확인할 수 없습니다.");

    private final int status;
    private final String message;

    Code(int status, String message) {
      this.status = status;
      this.message = message;
    }
  }
}

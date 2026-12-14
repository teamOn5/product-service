# 장바구니 API

[장바구니 상세 명세](https://app.notion.com/p/14079de828af829b9c3f81ecaf5a1c37)를 기준으로 한다. 인증은 게이트웨이가 사용자 Bearer 토큰을 검증하고 `X-Account-Id`를 전달하는 기존 상품 서비스 계약을 사용한다. 게이트웨이의 상품 라우트에 `/api/v1/cart,/api/v1/cart/**`를 추가해야 외부에서 호출할 수 있다.

| 메서드 | 경로 | 결과 |
| --- | --- | --- |
| GET | `/api/v1/cart` | 쇼핑몰별 항목과 전체 합계 |
| POST | `/api/v1/cart/items` | 옵션 담기, 신규 201 및 수량 합산 200 |
| PATCH | `/api/v1/cart/items/{cartItemId}` | 절대 수량 및 옵션 변경 |
| GET | `/api/v1/cart/items/{cartItemId}/options` | 같은 상품의 판매 옵션 조회 |
| DELETE | `/api/v1/cart/items/{cartItemId}` | 개별 삭제 |
| POST | `/api/v1/cart/items/bulk-delete` | `itemIds`로 일괄 삭제 |
| DELETE | `/api/v1/cart/items/sold-out` | 현재 품절 항목 삭제 |
| PUT | `/api/v1/cart/selection` | `ITEM`, `SHOP`, `ALL` 선택 |
| GET | `/api/v1/cart/shops/{cartShopId}/coupons` | 보유 쿠폰 및 추천 조회 |
| PUT | `/api/v1/cart/shops/{cartShopId}/coupon` | `MANUAL`, `AUTO`, `NONE` 적용 |

담기와 변경은 실제 상품 상태와 판매 가능 재고를 확인한다. 수량이 부족하면 409를 반환한다. 장바구니에서 재고를 예약하거나 쿠폰을 소진하지 않는다. 장바구니 전체의 가격과 주문 가능 여부는 조회 시점의 값이다.

`CART_COUPON_GATEWAY_URL`에는 인증을 받는 게이트웨이 주소를 설정한다. 쿠폰 서비스의 `/api/v1/coupons/me`에 회원 Bearer 토큰, 쇼핑몰 UUID와 선택 상품 합계를 전달하고, 반환된 사용 가능 여부와 예상 할인액을 사용한다. 현재 쿠폰 응답은 상품별 및 라이브 조건을 제공하지 않는다.

배송비 정책은 전달받은 실제 정책만 사용한다. 예를 들어 `SPRING_APPLICATION_JSON`에서 `cart.shipping.policies`에 쇼핑몰 UUID별 `type`, `baseFee`, `freeShippingThreshold`를 지정할 수 있다. 유형은 `FREE`, `PAID`, `CONDITIONAL_FREE`다. 선택 상품이 있는 쇼핑몰에 정책이 없으면 배송비와 배송비 포함 결제 예정액은 `null`이며, 선택 상품이 없으면 배송비는 0이다. 실시간 방송 특가와 배송 예정 문구는 제공하는 계약이 확인되면 연결한다.

운영에서 스키마를 직접 관리할 때는 [장바구니 DDL](cart-schema.sql)을 적용한다. 초안 ERD의 장바구니 테이블을 사용하며 MySQL에서 회원·쇼핑몰·상품·옵션·쿠폰의 공개 식별자는 `CHAR(36)`으로 저장한다. 결제 후 정리는 주문 서비스 연동 시점에 연결한다. 명세에 제안된 주문서 생성 경로 `POST /api/v1/orders/checkout`과 주문서 ID의 확정은 주문 서비스 담당 범위다.

# 판매자 상품 옵션 (#26)

기본 경로는 `/api/v1/seller/shops/{shopUuid}/products/{productUuid}/options`이다. Gateway가 전달한 X-Account-Id로 활성 쇼핑몰 소유권과 상품 등록자를 확인한다.

| 메서드 | 경로 | 동작 |
|---|---|---|
| POST | 기본 경로 | values와 additionalPrice로 옵션을 생성하고 UUID를 반환한다. |
| GET | 기본 경로 | page와 size로 활성 옵션을 조회한다. |
| GET | /{optionUuid} | 조합 UUID, 선택값, 추가금을 반환한다. |
| PATCH | /{optionUuid} | additionalPrice를 수정한다. |
| DELETE | /{optionUuid} | 옵션을 비활성화한다. 마지막 활성 옵션은 보존한다. |

각 조합은 같은 항목 집합을 사용한다. 이미 존재하는 조합 등록은 409, 잘못된 입력은 400이다. 재고 수량 관리와 주문 연동은 feat/13에서 다룬다.

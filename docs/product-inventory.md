# 상품 재고 API

판매자 기본 경로는 `/api/v1/seller/shops/{shopUuid}/products/{productUuid}/inventories`다. Gateway가 전달한 X-Account-Id로 활성 쇼핑몰 소유자와 상품 등록자를 확인한다. 옵션 API는 조합과 추가금을 관리하고 재고는 아래 API에서 관리한다.

| 기능 | HTTP | 요청과 처리 |
|---|---|---|
| 204 재고등록 | POST /{optionUuid} | {"stockQuantity":12}. 초기 수량은 0 이상의 정수다. 같은 옵션에 이미 재고 행이 있으면 409. 상품 등록 시 재고를 함께 저장한 경우에는 수정 API를 사용한다. |
| 205 재고조회 | GET /{optionUuid}, GET 기본 경로 | 활성 옵션별 수량 조회. 목록은 page=0, size=20이 기본값이다. 미등록 옵션의 표시 수량은 0이다. |
| 206 재고수량수정 | PATCH /{optionUuid} | {"expectedQuantity":12,"stockQuantity":8}. 실제 수량이 바뀌었다면 409, 재고를 처음 등록해야 하면 404. |
| 207 재고차감 | POST /internal/v1/inventory/deductions | requestId, orderItemUuid, optionUuid, quantity. 판매 가능 상태와 잔여 수량을 확인한다. |
| 208 재고복구 | POST /internal/v1/inventory/restorations | requestId, deductionUuid, quantity. 원차감의 미복구 수량 안에서 부분 복구한다. |

시스템 명령은 내부망 전용이며 수량은 양의 정수다. 같은 requestId와 동일 본문은 최초 응답을 재사용하고 다른 본문은 409다. 성공 응답은 deductionUuid, quantityChange, quantityAfter를 제공한다. 비활성 옵션도 원차감 복구는 가능하며 판매 상태는 유지된다.

CQRS 조회는 product_option_read를 읽는다. 쓰기는 상품과 재고를 잠그고 재고·변경 이력·조회 모델을 한 트랜잭션에서 갱신한다. 배포 전 [재고 이력 마이그레이션](inventory-movements.sql)을 기존 DB에 적용한다.

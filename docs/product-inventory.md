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


## 주문 예약과 이벤트

배포 전에 [주문 예약 DDL](order-inventory.sql)을 적용한다. 내부 주문 서비스는 `PUT /internal/v1/inventory/reservations/{orderId}`에 `expiresAt`(UTC ISO-8601), `items`(orderItemUuid, optionUuid, quantity)를 보낸다. 동일 주문·동일 입력을 재전송하면 현재 예약 상태를 반환한다. 결제 전 직접 해제는 `POST /internal/v1/inventory/reservations/{orderId}/releases`를 사용한다.

예약·결제 확정·취소·만료는 각자 별도 트랜잭션이다. 한 단계 안에서 주문 행을 잠그고, 여러 상품을 건드리면 상품 ID 오름차순으로 잠근다. 예약에서 판매 가능 수량을 줄이고, 결제 확정은 상태만 변경한다. 취소·만료 시 해당 예약분을 되돌린다. 판매 가능 재고와 CQRS 조회 모델은 기존 재고 명령의 동기 갱신 경로를 사용한다. 예약 방식으로 주문을 처리할 때는 해당 주문에 기존 직접 차감 API를 함께 호출하지 않는다.

`LIVEPICK_INVENTORY_ORDER_EVENTS_ENABLED=true`로 예약 API, 만료 처리와 Kafka 연동을 함께 켠다. 기본 입력 토픽은 `order.events`이고, 주문 서비스는 공통 모듈의 EventEnvelope를 발행한다. eventId, eventType, aggregateUuid와 payload.orderUuid를 읽고 OrderCanceled의 payload.wasPaid, cancelType, canceledItems를 처리한다. 결제 후에는 canceledItems에 포함된 주문 항목만 복구하며, 이미 복구한 항목은 건너뛴다. 결제 서비스의 payment.events는 주문 서비스가 소비하고 상품 서비스는 주문의 확정 이벤트를 받는다. OrderPaid가 만료·해제 이후 도착하면 차감 없이 `InventoryConfirmationRejected`를 아웃박스에 한 건 기록한다. 기본 출력 토픽은 `product.events`이며, 주문·결제 소비자는 eventId로 재전송을 중복 제거한다. InventoryConfirmationRejected는 상품 서비스의 발행 계약이다. 주문 서비스의 수신기가 이 메시지를 처리하면 기존 OrderCancelRequested 흐름으로 결제 모듈에 전체 환불을 요청한다. 기존 PG 취소의 멱등 키는 주문 취소 요청 UUID다.

### 주문 Feign API

| API | 본문 |
|---|---|
| POST /internal/stocks/reserve | orderUuid, items[{productUuid, optionCombinationUuid, quantity}] |
| POST /internal/stocks/release | orderUuid |

옵션 UUID가 없으면 해당 상품의 기본 조합을 사용한다. 예약 요청에는 주문 항목 UUID가 없으므로 결제 완료 이벤트의 항목을 예약 내역과 연결해 이후 부분 취소에서 실제 주문 항목을 식별한다. Feign 예약은 상품 서비스가 TTL을 정한다. 기본값은 20분이며 `LIVEPICK_INVENTORY_RESERVATION_TTL`로 조정한다.

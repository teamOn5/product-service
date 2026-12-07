# 상품 기본 정보 등록

기능명세 193번의 판매자 상품 기본 정보 등록을 구현한다. 이미지·옵션·재고는 각각 별도 기능으로 저장한다. 대표 이미지와 옵션별 초기 재고를 포함한 등록 완료 조건을 충족하면 후속 기능이 `ProductCreated`를 발행 대기 상태로 저장한다.

## API

`POST /api/product/shops/{shopId}/products`

인증된 쇼핑몰 소유자가 호출한다. `Idempotency-Key` 헤더는 영문자, 숫자, 점, 밑줄, 콜론, 하이픈을 포함할 수 있으며 길이는 1~100자다. 클라이언트는 동일 등록을 재시도할 때 같은 키를 보낸다.

```json
{
  "categoryId": "f67a46df-1e62-4b75-abfa-27ef8b6ec75a",
  "productName": "기본 티셔츠",
  "productDescription": "면 소재 티셔츠입니다.",
  "regularPrice": 20000,
  "salePrice": 18000,
  "saleStatus": "ON_SALE"
}
```

`salePrice`는 생략할 수 있다. `ON_SALE`, `SALE_ENDED`, `SCHEDULED`는 각각 판매중, 판매종료, 판매예정에 대응하는 코드다. 기본 등록 시 판매 상태를 저장하고 노출 여부는 `false`로 둔다. 상세 설명은 `product.detail_content`에 저장한다.

| 상태 | 처리 결과 |
| --- | --- |
| 201 | 상품을 등록하거나 동일 요청을 재처리했다. 응답의 `productId`는 동일하다. |
| 400 | 필수값, 요청 키 형식, 가격, 카테고리 또는 판매 상태를 확인한다. |
| 401 | 서버가 인증한 판매자 정보가 필요하다. |
| 403 | 해당 쇼핑몰에 상품을 등록할 권한이 없다. |
| 409 | 같은 판매자가 같은 쇼핑몰에서 동일 요청 키를 다른 상품 정보로 사용했다. |

## DB와 연동 확인

- [DB 변경안](product-registration-schema.sql)은 통합 SQL `live_pick_completed (3).sql`의 `product`에 적용하는 검토용 SQL이다. 기존 상품의 쇼핑몰을 확인할 수 있을 때만 값을 이관한다. 쇼핑몰 테이블이 같은 DB에 있고 이관이 끝나면 주석의 역참조 제약을 적용할 수 있다.
- MySQL의 유일 제약이 중복 저장을 막는다. 기존 요청을 재조회할 때는 등록 당시의 요청 지문을 비교하며, 상품이 이후에 수정되거나 소프트 삭제되어도 기존 키를 재사용해 새 상품을 만들지 않는다. 상품과 상품 목록 반영은 같은 트랜잭션으로 처리한다.
- `shop`, `shop_admin`, `product_category`, `product_list_read`가 같은 DB에 있다는 전제다. 판매자 목록은 소유한 쇼핑몰의 비노출 상품도 조회할 수 있어야 한다. 팀이 확정한 판매 상태 코드와 인증 방식, API 경로를 확인한다.
- 배포 전에 마이그레이션과 인증을 확인하고 MySQL에서 동시 중복 요청과 목록 반영 실패 시 롤백을 검증한다. `livepick.product.registration.enabled`는 기본 비활성이다.

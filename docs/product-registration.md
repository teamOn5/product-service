# 상품 등록 및 관리

등록 요청의 상품 정보, 이미지, 옵션 조합과 초기 재고를 한 트랜잭션에서 저장한다. 검증이 끝난 상품은 노출 상태로 등록되고 판매 상태는 요청한 값을 사용한다.

## 판매자와 일반 사용자 API

판매자 기본 경로는 `/api/v1/seller/shops/{shopUuid}/products`다. 목록에서 `GET`으로 조회하고 `POST`로 등록한다. `/{productUuid}`에는 `GET` 상세, `PATCH` 부분 수정, `DELETE` 논리 삭제를 제공한다. 삭제 성공은 204, 등록 성공은 201과 상세 URI를 담은 `Location`을 반환한다.

Gateway Swagger의 **Authorize**에 로그인으로 받은 액세스 토큰을 넣어 호출한다. Gateway가 토큰에서 사용자 UUID를 꺼내 `X-Account-Id`를 주입한다. 상품 서비스는 신뢰된 내부 경로에서 이 헤더를 받고, 각 요청에서 활성 쇼핑몰 소유권을 확인한다.

`PATCH`에서 생략한 필드는 유지한다. 할인가는 `salePrice`로 설정하고 `clearSalePrice: true`로 해제한다. `representativeImage`는 대표 이미지를 교체한다. `images`와 `detailImages`는 전달한 목록으로 해당 유형을 교체하며 빈 배열을 보내면 해당 유형의 이미지를 모두 제거한다.

`options`를 보내면 판매 옵션의 전체 목록을 갱신한다. 기존 조합을 수정할 때는 조회 응답의 `combinationUuid`와 같은 옵션 값 조합을 보낸다. 새로운 값 조합에는 UUID를 생략한다. 목록에서 빠진 기존 조합은 비활성화하고 재고와 이력은 보존한다. `stockQuantity`는 설정할 재고 수량이다. 기존 조합에는 조회 시점의 수량을 `expectedQuantity`로 함께 보낸다. 현재 수량과 다르면 409를 반환하며 전체 수정이 롤백된다.

판매자와 공개 목록·상세 응답은 `contents`에서 대표·상품·상세 이미지, 옵션 조합 UUID와 옵션별 재고를 제공한다. 판매자 조회에는 등록자 UUID도 표시한다.

일반 사용자는 `GET /api/v1/products`와 `GET /api/v1/products/{productUuid}`를 사용한다. 공개 상태이며 삭제되지 않은 상품만 조회하고 초안은 제외한다. 목록에서 다음 조건을 함께 사용할 수 있다.

| 파라미터 | 동작 |
| --- | --- |
| `keyword` | 상품명 부분 검색, 최대 100자 |
| `categoryUuid` | 카테고리 UUID 일치 |
| `status` | 판매 상태 일치 |
| `minPrice`, `maxPrice` | 요청 범위와 상품 판매가 범위가 겹치는 상품. 활성 옵션이 있으면 옵션 추가금을 포함한다. |
| `sort` | `NEWEST`(기본), `PRICE_ASC`, `PRICE_DESC`, `NAME_ASC`. 가격 정렬은 상품의 최저 판매가를 기준으로 한다. |
| `page`, `size` | 0 기반 페이지, 기본 20개, 최대 100개 |

예시 `GET /api/v1/products?keyword=티셔츠&minPrice=10000&sort=PRICE_ASC&page=0&size=20`.

## 등록 요청

`POST /api/v1/seller/shops/{shopUuid}/products`를 사용한다. 경로의 `shopUuid`는 쇼핑몰 공개 UUID다. 호출할 때마다 새 상품이 등록된다.

```json
{
  "categoryId": "f67a46df-1e62-4b75-abfa-27ef8b6ec75a",
  "productName": "기본 티셔츠",
  "productDescription": "면 소재 티셔츠",
  "detailContent": "소재와 세탁 방법을 포함한 상품 상세입니다.",
  "regularPrice": 20000,
  "salePrice": 18000,
  "saleStatus": "ON_SALE",
  "representativeImage": {
    "imageUrl": "https://images.example.com/cover.webp",
    "contentType": "image/webp",
    "sizeBytes": 120000
  },
  "images": [],
  "detailImages": [],
  "options": [
    {
      "values": [{"name": "색상", "value": "검정"}, {"name": "사이즈", "value": "M"}],
      "additionalPrice": 1000,
      "stockQuantity": 15
    },
    {
      "values": [{"name": "색상", "value": "검정"}, {"name": "사이즈", "value": "L"}],
      "stockQuantity": 4
    }
  ]
}
```

`regularPrice`는 정가, `salePrice`는 선택 입력인 할인가다. 대표 이미지는 한 개가 필수이며 상품·상세 이미지는 각각 최대 10개다. 먼저 업로드된 HTTP(S) 이미지 URL과 MIME 유형·파일 크기를 전달한다. 지원 형식은 JPEG·PNG·WEBP이며 최대 크기는 파일당 10MB다. 상품 API는 전달된 메타데이터를 검증한다. 실제 파일 크기·형식과 업로드 소유권 확인은 업로드 연동에서 담당해야 한다.

옵션이 없는 상품은 `values: []`인 기본 옵션 한 개에 재고를 설정한다. 옵션별 재고는 0 이상의 정수다. 가격 검색에는 활성 옵션 추가금을 포함한 최저·최고가를 사용한다.

| 상태 | 처리 결과 |
| --- | --- |
| 201 | 새 상품을 등록하고 응답에 `productId`를 반환한다. |
| 400 | 필수값, 가격, 카테고리 또는 판매 상태를 확인한다. |
| 401 | 서버가 인증한 판매자 정보가 필요하다. |
| 403 | 해당 쇼핑몰에 상품을 등록할 권한이 없다. |
| 503 | 쇼핑몰·카테고리 서비스의 정상 응답을 확인할 수 없어 등록을 중단했다. |

## DB와 연동 확인

- 팀의 [기본 DDL](01-product-db-ddl.sql)은 상품 이미지, 옵션 항목·값·조합, 옵션별 재고와 조회 모델을 제공한다. 판매자 UUID와 이미지 MIME·크기 컬럼은 [보완 마이그레이션](product-full-registration-schema.sql)을 추가한다. 기존 행의 누락된 등록자·이미지 메타데이터는 확인 가능한 원본이 있을 때만 보정한다.
- 등록과 수정은 원본과 목록·상세·옵션 조회 모델을 같은 트랜잭션에서 갱신한다. 삭제는 상품과 이미지를 논리 삭제하고 옵션을 비활성화하며 조회 모델을 제거한다.
- 쇼핑몰 서비스의 `GET /api/v1/seller/shop/{shopUuid}`에 동일한 사용자 UUID를 해당 서비스의 계약인 `X-User-UUID`로 보내 소유권을 확인한다. 카테고리 서비스의 `GET /api/v1/categories/{categoryUuid}`로 활성 카테고리를 확인한다.
- 판매자와 공개 상품 API는 애플리케이션 시작 시 등록한다. 판매자 API를 호출하려면 `PRODUCT_SHOP_BASE_URL`과 `PRODUCT_CATEGORY_BASE_URL`에 확인된 내부 서비스 주소를 설정한다. 연결 정보가 없어도 앱과 Swagger는 실행되며, 권한·카테고리 확인이 필요한 요청은 503을 반환한다.
- 로컬에서는 프로젝트 루트에서 `./gradlew bootRun --args="--spring.config.import=file:./.env[.properties]"`로 실행하면 해당 실행에만 `.env`를 적용한다. Windows에서는 `.\gradlew.bat`를 사용한다. 배포는 실행 환경에서 환경변수를 주입한다.

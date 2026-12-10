# 상품 서비스 작업 이력과 초보자 실행 가이드

2026년 12월 9일 기준

상품 서비스는 판매자가 쇼핑몰에 상품을 등록하고 관리할 수 있게 하며, 일반 사용자에게는 공개 상품을 보여준다. 지금은 상품명과 가격뿐 아니라 대표 이미지, 상품 이미지, 상세 이미지, 옵션 조합과 옵션별 재고까지 함께 등록한다.

기존 이슈 #10의 [PR #20](https://github.com/teamOn5/product-service/pull/20)은 `develop`에 머지됐다. 이후 진행한 JPA 전환, 팀 DB 설계 반영, 전체 상품 등록, Swagger 개선, 계정 헤더 변경은 현재 로컬 `feat/10`의 작업 내용이다. Gateway의 판매자 상품 경로도 로컬 Gateway 저장소에 수정되어 있다.

## 처음 읽는 사람을 위한 용어

| 용어 | 뜻 |
| --- | --- |
| API | 화면이나 다른 서비스가 서버에 기능을 요청할 때 정해진 주소와 입력 형식 |
| CRUD | 등록(Create), 조회(Read), 수정(Update), 삭제(Delete) |
| Gateway | 로그인 토큰을 확인하고 요청을 알맞은 서비스에 전달하는 공통 입구 |
| UUID | 상품, 쇼핑몰, 사용자 등을 구분하는 식별자. 상품 내부의 숫자 PK는 DB 처리에 사용한다. |
| DTO | 요청이나 응답의 데이터 모양을 정의하는 Java 타입 |
| JPA | Java 엔티티와 DB 테이블을 연결해 읽기·쓰기를 처리하는 방식 |
| DDL | 테이블, 컬럼, 제약을 만드는 SQL |
| 트랜잭션 | 함께 성공해야 하는 DB 작업의 묶음. 한 단계가 실패하면 앞 단계 변경도 되돌린다. |
| 논리 삭제 | 행에 삭제 시각을 기록하고 일반 조회에서 빼는 방식 |
| 조회 모델 | 화면이나 다른 요청이 필요한 값을 빠르게 조회하도록 정리해 둔 별도 테이블 |
| Swagger | API 주소, 입력값, 응답을 확인하고 시험 호출할 수 있는 화면 |
| PR | 작업 브랜치의 변경을 대상 브랜치에 반영하기 전에 검토를 요청하는 GitHub 기능 |

## 작업이 진행된 순서

1. **팀 규칙을 스킬로 정리했다.** 오전 스크럼에서는 개발 내용과 담당 리뷰어를 확인하고, 오후에는 진행 항목과 트러블슈팅을 돌아보도록 했다. 집중 40분·휴식 20분, 문제를 30분 이상 혼자 붙잡지 않는 규칙, 작성자와 리뷰어의 책임, 팀원별 AI 도구 목록도 담았다.
2. **Java와 서비스 연동 규칙을 보강했다.** 초기 자료의 탭 규칙을 후속 첨부의 Google Java Style 기준으로 교체했다. 공백 2칸, 줄 길이 최대 100자, 계층별 책임, DTO, 외부 UUID, 페이징, soft delete와 조회 성능 규칙을 정리했다. 공통 모듈은 실제 배포물의 클래스·메서드를 확인해 사용하도록 했으며, Kafka 공통 이벤트 모듈의 사용 가능 여부도 확인하도록 했다.
3. **이벤트 스토밍에서 API를 설계했다.** 판매자와 일반 사용자 컨트롤러를 구분했다. 처음에는 기능명세 193번의 기본 정보 저장을 먼저 구현하고, 이미지·옵션·재고를 등록하는 완료 단계는 뒤에 연결하는 방식이었다. 구현을 잠시 되돌려 설계만 전달한 뒤, 다시 승인받아 이슈 10 작업 브랜치에서 개발했다.
4. **판매자 CRUD와 공개 검색을 구현했다.** 등록·목록·상세·부분 수정·논리 삭제를 만들었다. 공개 목록에 상품명 검색, 카테고리·상태·가격 범위, 최신·가격·상품명 정렬, 페이지나누기를 추가했다. 초기에는 JDBC로 구현하고 중복 등록 방지 키를 사용했다.
5. **로컬 DB와 실행 설정을 추가했다.** Docker Compose에 MySQL 8.4와 MongoDB 8.0을 구성하고, 호스트에서 MySQL 로그인·쿼리와 MongoDB ping을 확인했다. 실제 접속값은 Git에서 제외되는 `.env`에 두고 `.env.example`을 추가했다. Hibernate의 `ddl-auto: update`도 설정했다.
6. **검토에서 실행과 배포의 차이를 확인했다.** 빈 로컬 DB에는 기본 상품 테이블이 없었고, 당시 판매자·공개 API의 활성화 설정도 기본적으로 꺼져 있었다. 신규 상품이 비노출 상태에 머무는 흐름과, 기본가 수정 시 옵션 가격 범위를 잃을 수 있는 부분도 확인했다.
7. **Git 변경을 기능별로 커밋하고 리뷰 구조를 정리했다.** HTTPS 푸시가 처음에는 `403`으로 거부됐다. 저장된 fine-grained PAT로 계정 조회는 성공했지만 Git 쓰기 엔드포인트가 거부하는 상태였다. 사용자 설정 이름은 저장소와 전역에서 `ryeonjingit`으로 맞췄고, 푸시 권한은 별도로 해결된 뒤 원격 작업을 진행했다.
8. **기존 Draft PR을 단일 PR로 통합했다.** 처음에는 당시 컨벤션에 따라 [#16](https://github.com/teamOn5/product-service/pull/16), [#17](https://github.com/teamOn5/product-service/pull/17), [#18](https://github.com/teamOn5/product-service/pull/18), [#19](https://github.com/teamOn5/product-service/pull/19)로 분할했다. 이후 요청에 따라 `feat/10`으로 통합하고 기존 PR을 닫았다. 정리 당시 원격에는 `main`, `develop`, `feat/10`만 남겼다. 삭제 전 Git 복구 번들을 검증했고, 기존 등록 기반을 포함한 11개 커밋은 PR #20에서 보존했다.
9. **Swagger 문서가 비는 원인과 500 오류를 구분했다.** 문서는 Gateway와 상품 서비스에서 같은 경로를 사용했다. 빈 문서에는 배포 브랜치와 컨트롤러 활성화 여부가 영향을 줄 수 있었고, 문서 응답이 500이던 당시에는 Spring Boot 4.0.x와 springdoc 2.6.0의 호환 문제가 확인됐다. 현재 상품 서비스는 springdoc 3.0.3을 사용하며 공개·판매자 API를 별도 태그로 보여준다.
10. **JDBC 쓰기·조회에서 JPA로 전환했다.** JDBC 저장소와 수동 빈 설정, `ProductRegistrationReferences`, `JpaProductRegistrationStore`, 중간 등록 인터페이스를 제거했다. 상품 저장은 `ManageProducts`, 조회는 `ProductCatalog`, DB 접근은 JPA Repository가 처리한다. 쇼핑몰 소유권과 카테고리 유효성 확인은 해당 서비스에 요청한다.
11. **팀 DDL의 17개 테이블을 엔티티에 매핑했다.** 원본 DDL 적용 시 옵션 조합 외래 키 이름이 MySQL의 64자 제한을 초과했다. 저장소의 DDL 사본에서는 이 이름을 줄였다. 상품 원본과 목록·상세·옵션 조회 모델을 연결하고, 옵션 가격 범위를 사용해 검색하도록 수정했다.
12. **Gateway 계약과 요청 DTO를 정리했다.** 판매자 경로는 `/api/v1/seller/shops/{shopUuid}/products`로 통일했다. 중복된 비버전 경로와 `Idempotency-Key` 및 전용 마이그레이션을 제거했다. Swagger 인증 입력은 Bearer 토큰이며, 사용자 UUID 입력란은 숨겼다. 활성화 조건을 제거해 앱 시작 시 컨트롤러가 등록되며, 각 HTTP 입력은 전용 요청 DTO에서 검증한다.
13. **상품 등록을 이벤트 스토밍의 전체 범위로 확장했다.** 대표·상품·상세 이미지, 옵션 조합, 옵션별 초기 재고를 함께 저장한다. 수정은 기존 옵션 UUID를 보존하며, 삭제는 이미지·옵션·조회 모델까지 처리한다. 등록자와 이미지 메타데이터에 필요한 컬럼을 보완했다.
14. **최종 계정 헤더를 맞췄다.** 이전에 사용한 `USER_UUID_HEADER`, `X-User-UUID`, `X-User-Id` 및 중간 오타 `accountdent`를 거쳐 상품 API의 수신 방식은 `@RequestHeader(value = "X-Account-Id", required = false) UUID accountId`로 확정했다. 쇼핑몰 서비스가 받는 요청 헤더는 해당 서비스 계약인 `X-User-UUID`를 사용한다.
15. **PR 안내를 간결하게 바꿨다.** 파일 수·변경 줄 수 제한과 그에 따른 PR 스택 규칙을 삭제했다. 이슈 하나당 작업 브랜치와 PR 하나를 사용하며, 변경은 기능별 커밋으로 나눈다. PR 본문에는 목적 한 문장, 주요 변경, 검증 결과를 짧게 넣는다.

## 현재 API

| 사용하는 사람 | 메서드 | 주소 | 결과 |
| --- | --- | --- | --- |
| 판매자 | POST | `/api/v1/seller/shops/{shopUuid}/products` | 상품 등록, `201`, 상품 ID와 `Location` 헤더 |
| 판매자 | GET | `/api/v1/seller/shops/{shopUuid}/products` | 해당 쇼핑몰의 상품 목록 |
| 판매자 | GET | `/api/v1/seller/shops/{shopUuid}/products/{productUuid}` | 상품 상세 |
| 판매자 | PATCH | `/api/v1/seller/shops/{shopUuid}/products/{productUuid}` | 전달한 항목의 부분 수정 |
| 판매자 | DELETE | `/api/v1/seller/shops/{shopUuid}/products/{productUuid}` | 논리 삭제, `204` |
| 일반 사용자 | GET | `/api/v1/products` | 공개 상품 목록 |
| 일반 사용자 | GET | `/api/v1/products/{productUuid}` | 공개 상품 상세 |

판매자 요청은 Gateway를 거쳐야 한다. Swagger의 **Authorize**에 로그인으로 받은 액세스 토큰을 넣으면, Gateway가 토큰에서 UUID를 꺼내 `X-Account-Id`로 전달한다. 상품 서비스는 쇼핑몰 서비스에서 활성 쇼핑몰 소유권을 확인한다. 공개 조회는 비노출·삭제·초안 상품을 제외하고 등록자의 계정 UUID는 판매자 조회에서만 제공한다.

### 등록할 때 입력하는 값

| 입력 | 규칙 |
| --- | --- |
| `shopUuid` | URL에 넣는 쇼핑몰 UUID |
| `categoryId` | 활성 카테고리 UUID |
| `productName` | 필수, 최대 100자 |
| `regularPrice`, `salePrice` | 정가는 0 초과. 선택 입력인 할인가는 0 초과이고 정가 이하 |
| `saleStatus` | 판매중 `ON_SALE`, 판매종료 `SALE_ENDED`, 판매예정 `SCHEDULED` |
| `representativeImage` | 필수 1개 |
| `images`, `detailImages` | 상품 이미지와 상세 이미지 각각 최대 10개 |
| 이미지 한 개 | 업로드된 HTTP(S) URL, MIME 유형, 크기. JPEG·PNG·WEBP, 파일당 10MiB 이하 |
| `options` | 옵션 값 조합과 재고. 옵션 없는 상품도 `values: []`인 기본 옵션 하나로 재고를 설정 |
| `stockQuantity` | 옵션별 0 이상의 정수 |
| `productDescription`, `detailContent` | 간단 설명과 상세 설명을 별도 필드로 저장 |

모든 값이 검증되면 상품은 노출 상태로 등록된다. 같은 등록 요청을 여러 번 보내면 각각 새 상품이 생성된다. 전체 JSON 예시는 [상품 등록 및 관리 API](product-registration.md)에 있다.

### 조회하고 수정할 때

- 목록 페이지는 `page=0`부터 시작하며 `size=20`이 기본이고 최대 100이다.
- 공개 검색은 `keyword`, `categoryUuid`, `status`, `minPrice`, `maxPrice`를 함께 사용할 수 있다. 활성 옵션의 가격 범위와 요청 범위가 겹치면 결과에 포함한다. 정렬은 `NEWEST`, `PRICE_ASC`, `PRICE_DESC`, `NAME_ASC`를 지원한다.
- 목록과 상세에는 `contents` 안에 대표·상품·상세 이미지, 옵션 UUID, 옵션별 재고가 들어간다.
- `PATCH`에서 생략한 값은 유지한다. `clearSalePrice: true`는 할인가를 해제한다. 이미지 배열을 보내면 해당 유형만 교체하고 빈 배열이면 해당 유형을 제거한다.
- 옵션 목록을 보내면 활성 옵션을 갱신한다. 기존 조합의 재고·가격을 변경할 때는 해당 UUID와 같은 옵션 값을 보낸다. 새 값 조합은 기존 UUID를 빼고 보낸다. 목록에서 빠진 이전 옵션은 비활성화하며 해당 재고와 이력을 보존한다.
- 상품 삭제 시 상품·이미지는 논리 삭제하고 옵션을 비활성화하며 목록·상세·옵션 조회 모델에서 제거한다.

### 요청과 DB 사이의 흐름

1. 컨트롤러가 `ProductCreateRequest`, `ProductUpdateRequest`, `ProductSearchRequest`, `SellerProductListRequest`에 값을 넣는다.
2. DTO가 필수값, 길이, 값 범위, 함께 받은 가격의 관계 등을 검증한다. 서비스에서는 쇼핑몰 소유권, 카테고리, 기존 값과 합친 최종 상태를 검증한다.
3. JPA가 상품 원본과 이미지·옵션·재고를 저장하고 목록·상세·옵션 조회 모델을 같은 트랜잭션에서 갱신한다.
4. 조회는 상품 외부 UUID를 받고, 목록의 이미지·옵션·재고를 페이지 단위로 묶어서 읽는다.

## DB 구성과 적용할 SQL

| 역할 | 주요 테이블 |
| --- | --- |
| 상품 원본과 이미지 | `product`, `product_image` |
| 옵션 이름·값·조합·연결 | `product_option_key`, `product_option_value`, `product_option_combination`, `product_option_combination_value` |
| 재고·이력·알림 | `product_inventory`, `product_inventory_history`, `product_inventory_alert_setting` |
| 조회 기록과 일괄 작업 | `product_view_count`, `product_bulk_job`, `product_bulk_job_result` |
| 조회 모델 | `product_list_read`, `product_detail_read`, `product_option_read` |
| 이벤트 저장과 처리 기록 | `product_outbox`, `catalog_processed_events` |

스키마를 SQL로 관리하는 환경의 새 DB에는 [팀 기본 DDL](01-product-db-ddl.sql)을 적용한 다음 [전체 등록 보완 마이그레이션](product-full-registration-schema.sql)을 적용한다. 기존 스키마에 필요한 컬럼은 `product.seller_uuid`, `product_image.content_type`, `product_image.size_bytes`다. 세 컬럼은 기존 데이터를 유지할 수 있도록 NULL을 허용한다. 기존 등록자나 이미지 정보는 신뢰할 수 있는 원본이 있을 때 보정한다. 위 테이블 전체는 엔티티에 매핑했으며, 재고 알림·일괄 작업·이벤트 발행은 테이블 매핑 범위에 포함된다.

이미지 예시 URL은 파일 업로드를 대신하지 않는다. 상품 API는 제출된 URL, MIME 유형, 크기 정보를 검사한다. 실제 파일 형식·크기·업로드 소유권 검증과 파일 저장은 이미지 업로드 연동의 역할이다.

## 로컬에서 실행하고 호출하기

아래 명령은 프로젝트 루트의 PowerShell에서 실행한다.

### 1. DB와 환경변수 준비

처음 실행하는 환경이라면 `.env.example`을 `.env`로 복사하고 MySQL 비밀번호를 정한다. 이미 데이터 볼륨을 초기화했다면 현재 DB 계정의 비밀번호를 사용한다. 실제 비밀번호는 문서나 Git에 기록하지 않는다.

```powershell
docker compose -p product-service-local -f docker-compose.local.yml up -d --wait
```

| 설정 키 | 용도 |
| --- | --- |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | MySQL 연결. 로컬 예시는 `127.0.0.1:3306/product_db`와 `product` 계정 |
| `LOCAL_MONGODB_URI` | 로컬 MongoDB 연결. 예시는 `mongodb://127.0.0.1:27017/product_db` |
| `SPRING_DATA_MONGODB_URI` | 서버에서 MongoDB 주소를 별도로 주입할 때 사용하는 설정 |
| `SPRING_DATA_REDIS_HOST`, `SPRING_DATA_REDIS_PORT`, `SPRING_DATA_REDIS_PASSWORD` | Redis 주소, 포트와 비밀번호 |
| `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` | Gateway가 서비스를 찾는 Eureka 주소 |
| `PRODUCT_SHOP_BASE_URL`, `PRODUCT_CATEGORY_BASE_URL` | 판매자 권한과 카테고리 검증을 위한 실제 내부 서비스 주소 |

로컬 Compose는 MySQL과 MongoDB를 실행한다. 두 포트는 Windows 호스트의 `127.0.0.1`에만 공개하고, DB 데이터는 Docker 볼륨에 보관한다. Redis·Eureka·쇼핑몰·카테고리 서비스는 사용하는 환경에 맞춰 연결한다.

### 2. 상품 서비스와 Swagger 열기

```powershell
.\gradlew.bat bootRun --args="--spring.config.import=file:./.env[.properties]"
```

기본 포트는 **8081**이다. 위 명령은 해당 로컬 실행에만 프로젝트 루트의 `.env`를 적용한다. CI와 배포에서는 실행 환경이 설정값을 전달한다. GitHub Actions에서 비밀값이 필요하면 담당 워크플로가 GitHub Secrets 값을 해당 환경변수에 연결해야 한다.

- 상품 서비스 문서 JSON은 [localhost:8081/api/product/v3/api-docs](http://localhost:8081/api/product/v3/api-docs)에서 확인한다.
- 상품 서비스 단독 Swagger는 [localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html)이다.
- Gateway Swagger는 Gateway의 포트에서 연다. 로그인 후 **Authorize**에 액세스 토큰을 넣고 판매자 API를 실행한다. Gateway 문서 중계 경로는 `/service-docs/product-service/v3/api-docs`다. Gateway의 판매자 상품 v1 라우트 설정도 함께 떠 있어야 한다.

### 3. 오류 메시지에서 확인할 위치

| 보이는 증상 | 먼저 확인할 것 |
| --- | --- |
| `Unable to determine Dialect without JDBC metadata` | Hibernate가 DB 연결 정보를 읽지 못한 후속 오류다. 로그 앞부분에 나온 첫 JDBC 에러, DB 컨테이너 상태, 실행 프로세스의 데이터소스 환경변수를 확인한다. |
| `Driver ... does not accept jdbcUrl, ${SPRING_DATASOURCE_URL}` | JDBC URL 자리에 변수 이름이 그대로 들어갔다. 앱을 시작한 프로세스에 실제 URL이 전달되는지 확인한다. |
| Swagger `No operations defined in spec!` | 문서 JSON의 `paths`와 배포 커밋을 확인한다. 당시에는 컨트롤러 활성화 조건이 있었고 현재 코드는 이를 제거했다. |
| Swagger 문서 요청의 `500` 또는 Gateway의 `404` | 상품 서비스 문서 URL을 먼저 직접 호출한다. 예전 호환 조합은 Spring Boot 4.0.x와 springdoc 2.6.0이었고, 현재는 3.0.3이다. Gateway는 문서 상위 호출 실패를 404로 바꿀 수 있다. |
| 판매자 요청 `401` | Gateway에 유효한 액세스 토큰을 보내고 `X-Account-Id`가 주입되는지 확인한다. |
| 판매자 요청 `403` | 활성 쇼핑몰 소유권 및 Gateway의 판매자 권한을 확인한다. |
| 판매자 요청 `503` | `PRODUCT_SHOP_BASE_URL`, `PRODUCT_CATEGORY_BASE_URL`과 대상 서비스의 응답을 확인한다. |
| Git push `403` | `user.name`과 `user.email`은 커밋 작성자용이다. HTTPS 인증 계정, 토큰의 저장소 쓰기 권한, 조직 승인을 확인한다. |

## 팀 규칙과 검증 기록

- [팀 스킬](../skills/product-service-conventions/SKILL.md)은 Java 포맷, 요청 DTO, 공통 모듈, 도메인 범위, API, GitHub와 스크럼 규칙의 시작점이다. GitHub 이슈는 요청자를 담당자로 지정하고 조직 프로젝트에 연결한다. 커밋은 한글로 작성하고, PR에는 실제 AI 작업·개발자 작업·검증·토큰 사용량을 간단히 남긴다.
- `main`은 운영 배포, `develop`은 통합 개발 브랜치다. 직접 푸시를 금지하고 지정 리뷰자의 승인 후 머지한다. 이슈 10은 요청에 따라 `feat/10`을 사용했다. 작업 브랜치의 CI와 `develop`·`main` 배포 순서는 [GitHub 작업 규칙](../skills/product-service-conventions/references/github.md)에 정리되어 있다.
- 초기 단일 PR을 올릴 때 로컬 전체 테스트 12개가 통과했다. 이후 JPA 전환과 팀 DDL 적용 과정에서 임시 MySQL로 실제 저장과 검색을 검증했다.
- Gateway의 토큰 헤더 주입과 Swagger 문서 재작성 테스트는 26개가 통과했다. 판매자 v1 전환 시 할인가를 생략하면 상세 조회 모델에서 발생하던 500을 수정했다.
- 기능 플래그 제거와 전체 상품 등록 구현 시점에는 팀 DDL과 보완 마이그레이션을 적용한 임시 MySQL에서 테스트 10개가 통과했다. 등록·검색·상세·이미지 교체·기존 옵션 UUID 유지·재고 수정·논리 삭제를 확인했다.
- 마지막 `X-Account-Id` 수정 후에는 상품 컨트롤러 테스트를 다시 실행해 통과했다. 이 마지막 변경 이후 전체 MySQL 통합 테스트와 실제 로그인 토큰을 사용한 배포 Gateway 호출은 별도 확인 범위다.

운영 반영 시 확인할 사항은 기본 DDL과 추가 컬럼 적용, 기존 상품의 등록자·이미지 메타데이터 보정 여부, 실제 업로드 서비스가 검증한 이미지 연동, 배포 Gateway 라우트와 토큰 호출이다.

## PR #21의 GitHub Actions 빌드 실패 원인과 로컬 검증

- **증상** — 컴파일과 실행 파일 생성은 성공했지만 `NotificationServiceApplicationTests.contextLoads()`에서 실패했다. 이 테스트는 Spring 애플리케이션을 실제로 시작하므로 JPA도 데이터베이스에 연결한다.
- **원인** — 기존 CI는 MySQL을 시작하거나 접속 정보를 전달하지 않았다. 개발 PC의 `.env`도 Git에 포함되지 않는다. Hibernate가 연결된 DB의 종류와 버전을 확인하지 못하면서 `DialectFactoryImpl`에서 오류가 발생했다. 별도로 JPA 통합 테스트 3개는 실행 조건이 설정되지 않아 건너뛰었다.
- **CI 상태** — 테스트 DB를 추가하는 워크플로 수정안은 로컬에서 되돌렸다. PR #21에는 반영되지 않았다.
- **검증 방법** — `PRODUCT_JPA_INTEGRATION_TEST=true`로 통합 테스트까지 활성화하고 `./gradlew clean build --no-daemon`을 실행한다. 테스트 리포트에서 실패와 건너뛴 테스트가 각각 0개인지 확인한다.
- **로컬 검증 결과** — 임시 MySQL 8.4와 테스트 전용 계정에서 두 SQL을 적용한 뒤 clean build에 성공했다. 테스트 10개 중 실패 0개, 건너뜀 0개였다.

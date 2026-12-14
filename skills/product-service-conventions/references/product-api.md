# 상품 API, 공통 모듈과 연동

## 서비스 경계

- 상품 등록 이벤트 스토밍의 Aggregate에는 판매자, 대표 이미지, 상품 이미지, 상품명, 카테고리, 판매가·할인가, 판매 상태, 상세 이미지, 옵션과 옵션별 재고가 포함된다. 판매자 UUID는 Gateway의 `X-Account-Id`에서 받는다. 등록 API의 입력과 등록 완료 시 필요한 저장 상태를 구분한다.
- 등록 완료 전에는 대표 이미지 1개, 상품·상세 이미지 각 최대 10개, 파일당 10MB 이하 및 JPG·JPEG·PNG·WEBP 제한, 옵션별 0 이상의 정수 재고 등 합의된 정책을 검증한다. 이미지·옵션·재고를 단계별로 받는 경우 저장 책임과 등록 완료 시점을 API 명세에 명시한다.

- 상품 서비스는 명세에 배정된 상품 등록·관리·조회와 상품 데이터의 일관성을 담당한다. 이미지·옵션·재고 등은 승인된 기능 명세의 소유권과 작업 단위를 확인하고 구현한다.
- 쇼핑몰·카테고리 등 타 서비스가 소유한 데이터는 명세에 정의된 API로 필요한 정보만 얻는다. 다른 서비스의 Entity, Repository, DB에는 직접 접근하지 않는다. 쇼핑몰 소유자 관리, 사용자 대시보드, 주문·결제·배송·정산·통계, 라이브·숏폼 관리가 필요해 보이면 상품 서비스의 담당 범위를 개발자에게 확인한다.
- 영속 상품 데이터는 저장소의 MySQL 설정과 확정 DDL을 기준으로 한다. JPA 또는 JDBC 선택은 기존 구현과 명세를 따른다. Redis와 MongoDB가 설정돼 있어도 새 상품 기능에서의 용도는 확인 후 결정한다. 명세에 없는 스키마와 저장소를 임의로 추가하지 않는다.
- 신규 공개 REST API는 `/api/v1/…` 버전과 복수형 리소스를 기본으로 하며 판매자·관리자 API를 분리한다. 실제 상품 경로와 인증은 확정 명세 및 Gateway 라우팅을 따른다. 내부 API는 필요할 때만 제공하고 Gateway 외부 라우팅에서 제외한다. 내부 상품 경로의 설계 예시는 `/internal/v1/products/**`다. springdoc 경로는 프로젝트와 Gateway 설정을 확인한다.
- 원격 상품 등록 작업 브랜치(`origin/fix/#10-product-shop-uuid`)의 `docs/product-registration.md`에는 판매자 등록의 기존 경로와 쇼핑몰 공개 UUID, 멱등성 키, MySQL 유일 제약, 상품과 목록의 동일 트랜잭션이 문서화돼 있다. 변경 시 현재 브랜치와 확정 명세의 반영 여부를 확인한다.

## 먼저 확인할 공통 모듈

- 배포처는 GitHub Packages의 `https://maven.pkg.github.com/teamon5/common-module`이다. 사용 전에 `build.gradle`과 실제 해석된 의존성을 확인한다. `~/.gradle/caches/modules-2/files-2.1/com.teamon5/`의 sources JAR 또는 실제 사용 버전의 클래스에서 패키지, 메서드 서명, 자동 설정을 검증한다.
- 아래 버전과 API는 팀이 전달한 계약이다. 현재 `develop`의 `build.gradle`에는 저장소 설정이 있고 공통 모듈 의존성 선언은 없다. 확인 당시 로컬 캐시에는 기존 `common-module:0.0.1`만 있었다. 필요한 버전이나 API를 해결할 수 없으면 불일치를 보고하고 확인된 범위에서만 구현한다. 공통 기능의 로컬 복제나 메서드 서명 추측은 피한다.

| 모듈 | 검증할 API |
| --- | --- |
| `common-core:0.1.0` | `com.msa.common.core.error`의 `ErrorCode.status()`, `code()`, `message()`; `CommonErrorCode`의 `INVALID_INPUT`, `NOT_FOUND`, `CONFLICT`, `EXTERNAL_SERVICE_ERROR`; `BusinessException(errorCode)`, `(errorCode, detail)`, `(errorCode, cause)`; `ErrorCodeValidator.validate(ErrorCode[])` |
| `common-core:0.1.0` | `page.PageConstants`의 `DEFAULT_PAGE=0`, `DEFAULT_SIZE=20`, `MAX_SIZE=100`; `PageResult.of(content, page, size, totalElements)`, `CursorResult.of(content, nextCursor)` 및 각각의 `map()`; `type.MediaType`, `ShopRole`, `UserRole` |
| `common-web:0.1.0` | `com.msa.common.web.response`의 `ApiResponse<T>`, `ApiResponses.ok(data)`, `ok()`, `created(data)`, `fail(errorCode)`, `FieldErrorResponse`, `SuccessCode`의 `COMMON2000`, `COMMON2010` |
| `common-monitoring:0.1.2` | `com.msa.common.monitoring`의 가장 낮은 우선순위 환경 기본값 |

## 응답과 예외

- 외부·내부 API는 요청과 응답 DTO를 각각 `Request`, `Response`로 구분한다. 공통 `ApiResponses`를 사용하여 `ResponseEntity<ApiResponse<T>>`를 반환하며 HTTP 상태와 body의 `status`를 일치시킨다. 성공 데이터는 `data` 필드로 반환한다. 조회 데이터나 클라이언트에 필요한 생성 결과를 DTO로 반환하고, 데이터가 필요 없는 성공에는 확인한 공통 응답 메서드를 사용한다.
- 공통 상황은 `CommonErrorCode`와 공통 `BusinessException`을 사용한다. 상품 전용 코드가 필요하면 `ErrorCode`를 구현하는 `ProductErrorCode`에 정의한다. 신규 코드 형식은 팀의 서비스 접두어 패턴을 상품에 적용한 `PRODUCT` + 상태 3자리 + 순번 1자리다. 예시는 `PRODUCT4040`이다. 상수는 `PRODUCT_NOT_FOUND`처럼 대문자 snake case로 쓰고 `status()`는 400~599이며 코드에 포함된 상태와 일치해야 한다. `ErrorCodeValidator.validate(ProductErrorCode.values())`로 중복 등 계약을 검증하고 기존 확정 코드는 유지한다.
- `BusinessException`의 `detail`은 로그용이며 클라이언트에는 `errorCode.message()`를 보낸다. 응답 필드와 검증 오류 예시는 [에러 응답 예시](error-response.md)를 참고한다.
- `CommonWebAutoConfiguration`이 등록하는 `GlobalExceptionHandler`는 비즈니스·검증·타입 불일치·404·405·기타 예외를 처리한다. 동일 예외의 처리기를 서비스 내부에 추가하지 않는다.

## 내부 통신과 Kafka

- 서비스 간 호출이 필요한 기능에만 내부 API 또는 FeignClient를 추가한다. 대상 API의 명세를 먼저 확인하고 `ProductServiceApplication`과 Gradle 설정에서 Feign 활성화 여부를 확인한다. Eureka 기반 Feign 호출은 등록된 서비스 이름을 사용한다.
- 내부 API도 공통 응답 형식을 사용한다. 합의된 호출 계약이 원격 에러 전파를 요구하면 원격 에러 코드를 그대로 전파한다. 통신 방식이나 에러 매핑이 미확정이면 개발자에게 확인한다.
- 팀 자료 기준으로 `common-event`는 개발·배포 전이다. 공통 이벤트 클래스나 메서드를 참조하거나 임의로 만들지 않는다. Kafka 이벤트 작업이 필요하면 개발자에게 먼저 문의한다.

## 모니터링

`common-monitoring:0.1.2`를 실제로 사용할 때는 EnvironmentPostProcessor가 제공하는 아래 기본값을 `application.yaml`에 다시 선언하지 않는다.

- `management.endpoints.web.exposure.include=health,info,prometheus`
- `management.metrics.tags.application=${spring.application.name}`
- `management.metrics.distribution.percentiles-histogram.http.server.requests=true`
- `eureka.instance.metadata-map`의 `prometheus.scrape`, `prometheus.path`
- `eureka.instance.prefer-ip-address=true`

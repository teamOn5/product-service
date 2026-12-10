# Java 코드 스타일과 도메인 구조

## 포맷과 네이밍

- 새 코드와 수정 영역은 첨부 문서 후반의 Google Java Style(IntelliJ GoogleStyle)을 적용한다. 들여쓰기 2칸, 연속 줄 4칸, 최대 100자, 탭 금지다. 관련 없는 기존 코드는 포맷팅하지 않는다.
- K&R 중괄호를 사용하고 한 줄짜리 제어문에도 중괄호를 쓴다. 클래스 선언 다음에 빈 줄 한 개를 두고 연속 빈 줄은 한 개까지 허용한다. 닫는 중괄호 바로 앞에는 빈 줄을 두지 않는다.
- 긴 인자 목록과 메서드 체인은 세로 정렬 없이 줄바꿈한다. 줄을 나눈 이항·삼항 연산자는 다음 줄 앞에 둔다.
- static import 그룹 뒤에 빈 줄 한 개를 두고 일반 import를 배치한다. 각 그룹은 알파벳순이며 와일드카드와 미사용 import를 금지한다.
- 패키지는 `도메인.계층`, 클래스는 PascalCase, 메서드와 필드는 camelCase를 사용한다. DB 컬럼은 snake_case로 작성해 `@Column(name = …)`에 명시한다. Enum 상수는 `UPPER_SNAKE_CASE`를 사용한다.
- CRUD 메서드 이름에 동작과 대상을 함께 넣는다. 예시는 `getProduct`, `createProduct`, `updateProduct`, `deleteProduct`다. Controller와 Service의 동일 기능은 같은 이름을 사용한다.

## Controller

- `@RestController`, `@RequestMapping`, `@RequiredArgsConstructor`를 사용한다. 버전과 역할에 맞는 기존 경로 규칙을 따른다.
- HTTP 상태와 본문은 [공통 ApiResponses 계약](product-api.md)에 따라 한 번에 구성한다.
- 등록·수정 본문은 `ProductCreateRequest`, `ProductUpdateRequest`처럼 유스케이스별 전용 타입을 `presentation/request`에 선언하고 `@Valid @RequestBody`로 받는다. 공용 `Request` 내부 타입이나 서비스 명령을 HTTP 본문에 직접 바인딩하지 않는다.
- 검색·페이징 쿼리도 전용 Request 타입에 담고 `@Valid @ModelAttribute`로 받는다. 경로 식별자와 인증 헤더는 HTTP 위치에 맞게 별도 바인딩한다. 외부 리소스 식별자는 [UUID 규칙](api-data-access.md)을 적용한다.
- 필수 여부, 길이, 값의 범위는 Request에서 Jakarta Validation으로 선언한다. 함께 제출된 값의 관계는 DTO에서 검증하고, 부분 수정의 기존 데이터와 결합한 최종 상태나 소유권은 서비스에서 검증한다.
- 상품 컨트롤러와 서비스는 별도 활성화 애너테이션 없이 등록한다. Swagger에는 `@Tag`, `@Operation`, 인증 API에는 `@SecurityRequirement`를 적용한다.
- 인증 주체는 프로젝트에 정의된 역할별 Principal을 사용한다. 여러 역할이 같은 API에 접근하고 역할별 처리가 필요할 때는 타입으로 주체를 구분한다.
- 비즈니스 분기는 Service에 위임한다. Controller에서 Repository를 직접 호출하지 않는다.

## Service, Entity, DTO, Repository

| 계층 | 적용 규칙 |
| --- | --- |
| Service | `@Service`, `@RequiredArgsConstructor`. 쓰기는 `@Transactional`, 읽기는 `@Transactional(readOnly = true)`. 실패 시 `BusinessException(ErrorCode.XXX)`를 사용한다. Optional 조회 실패에 `orElseThrow`를 사용한다. 응답 데이터가 필요 없는 쓰기 메서드는 `void`로 선언한다. |
| Entity | 프로젝트 공통 `BaseEntity`가 있으면 상속한다. `@Getter`, `@NoArgsConstructor(access = PROTECTED)`와 `@Builder`를 붙인 private 생성자를 사용한다. 상태 변경은 도메인 메서드로 처리한다. `@Data`, `@Setter`, public 필드 변경을 금지한다. Enum은 `@Enumerated(EnumType.STRING)`을 사용하고 컬럼 길이와 유일성 제약을 명시한다. |
| Request DTO | `@Getter`, `@NoArgsConstructor`, Jakarta Validation, `@Schema`를 사용한다. |
| Response DTO | `@Getter`, `@Builder`, `private final` 필드, `@Schema`를 사용한다. Service 또는 `XxxResponse.from(entity)`에서 변환한다. API에 Entity를 직접 노출하지 않는다. |
| Repository | 도메인의 `infrastructure` 패키지에 `XxxRepository`를 둔다. `JpaRepository<Entity, PK>`에 실제 PK 타입을 사용하고 파생 쿼리를 우선한다. soft delete가 적용된 엔티티의 조회는 `…AndDeletedAtIsNull` 조건을 포함한다. |

## 패키지와 의존 방향

- 현재 구현의 계층과 명칭을 확인한다. 상품 등록 작업 브랜치에는 `product.presentation`, `product.application`, `product.domain`, `product.infrastructure`가 있다. 웹 어댑터는 유스케이스를 호출하고 도메인과 저장소 어댑터의 책임을 분리한다. 기존 패키지와 포트가 있으면 재사용한다.
- 판매자·관리자 컨트롤러는 담당 기능 도메인에 둔다. 예를 들어 상품 관리 API는 상품 도메인의 `AdminProductController`에서 제공한다.
- 인증 주체와 권한은 기존 보안 계약을 사용한다. 계정이나 쇼핑몰 소유권 관리의 별도 구현은 상품 도메인에 추가하지 않는다.

## 코드 수정, 주석, 테스트

- 한 메서드에 하나의 역할을 두고 관련 필드와 메서드를 함께 배치한다. 이름에 목적을 드러내고 복잡한 조건은 의미 있는 단위로 분리한다. 수정 요청 밖의 코드 변경과 불필요한 추상화를 피한다.
- 주석은 복잡한 비즈니스 규칙, 성능, 동시성, 트랜잭션처럼 코드만으로 이해하기 어려운 이유에 한정한다. 변경 위치와 목적은 작업 결과에 파일별로 보고한다. 개발자가 코드 안의 변경 표식을 요청하면 수정한 위치에만 간결하게 남긴다.
- 장식용 주석, 이모지, 중복 설명, AI 작성 표식은 수정 범위에서 정리한다. TODO/FIXME는 새로 추가하지 않고 남은 작업을 보고한다. 기존 TODO/FIXME는 개발자가 결정하기까지 보존한다.
- 테스트는 JUnit 5와 AssertJ를 사용하고 메서드 이름은 `상품코드가_중복되면_예외`처럼 작성한다. Spring 컨텍스트가 필요한 테스트는 `@ActiveProfiles("test")`를 사용하고 외부 인프라 의존 없이 실행되도록 한다.
- README에는 사용법을 작성한다. 작업 기록은 PR 등 작업 이력에 둔다.

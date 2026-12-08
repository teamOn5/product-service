# 외부 API UUID와 조회 규칙

## 외부 식별자

- UUID가 있는 리소스는 경로, 쿼리, 요청 본문, 응답 DTO에서 UUID를 외부 식별자로 사용한다. 경로 변수는 `{productUuid}`처럼 `{resourceUuid}` 형태로 지정한다. 상위 리소스를 참조하는 생성 요청에도 상위 리소스의 UUID를 사용한다.
- Controller와 Request DTO에서 `java.util.UUID`로 받는다. 필수 경로·쿼리 파라미터는 바인딩 필수 설정을 사용하고 필수 DTO UUID는 `@NotNull`로 검증한다. 선택 DTO UUID는 `null`을 허용한다. UUID에 `@NotBlank`를 사용하지 않는다.
- Service에서 UUID로 Entity를 조회한 뒤 내부 연관관계와 DB 처리에는 내부 PK를 사용한다. 저장 컬럼이 문자열이면 Repository 조회 직전에 `uuid.toString()`으로 변환한다.
- soft delete 엔티티는 `findByUuidAndDeletedAtIsNull` 형태로 조회한다. UUID가 있는 리소스의 숫자 PK는 새로 노출하지 않는다. UUID가 없는 하위 리소스는 숫자 ID를 사용할 수 있고 JPA FK나 JWT subject 같은 서버 내부 식별자는 기존 계약을 유지한다.

## 페이징과 성능

- 목록 API는 페이징한다. 공통 `PageConstants` 기준으로 페이지는 0부터 시작하고 기본 크기는 20, 최대 크기는 100이다. page와 size를 검증하고 0 기반 page를 `PageRequest.of(page, size, sort)`에 그대로 사용한다.
- 오프셋 페이지는 공통 `PageResult<T>`, 커서 기반 목록은 `CursorResult<T>`를 사용한다. 실제 서명은 [공통 모듈 확인 절차](product-api.md)를 따른다. JPA에서 전체 개수를 계산하는 오프셋 조회는 `Page<T>`를 사용하며 복잡한 조회는 명시적인 `countQuery`에 본 조회와 같은 필터 조건을 적용한다.
- 목록 조회에서 화면에 필요한 컬럼만 DTO Projection으로 가져온다. 읽기 Service는 `@Transactional(readOnly = true)`를 사용한다.
- soft delete 엔티티는 조회 조건에 `deletedAt is null`을 포함한다. 반복되는 검색·필터·정렬의 컬럼 조합에는 복합 인덱스를 검토한다.
- 연관관계는 기본적으로 `LAZY`를 사용한다. N+1이 발생하면 fetch join 또는 projection을 검토하되 페이징 쿼리에는 컬렉션 fetch join을 사용하지 않는다.
- 기본 정렬과 사용자 지정 정렬에 고유 키를 보조 기준으로 두어 정렬값이 같은 레코드의 순서를 고정한다.

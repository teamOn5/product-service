# 장바구니 조회 API 개발 설명서

회원이 장바구니 화면을 열면 `GET /api/v1/cart`가 자기 장바구니를 조회한다. 화면은 이 응답으로 스토어별 상품, 선택·품절 건수, 배송비, 쿠폰 할인, 최종 결제 예정액을 표시한다. [Notion 조회 명세](https://app.notion.com/p/56a79de828af8395b16b0167437df071)

## 파일을 읽는 순서

| 계층 | 파일 | 하는 일과 그렇게 둔 이유 |
| --- | --- | --- |
| 프레젠테이션 | [CartQueryController.java](../src/main/java/com/teamon5/livepick/cart/presentation/CartQueryController.java) | 브라우저가 보낸 HTTP 요청을 받는다. 인증된 회원의 ID를 조회 서비스에 넘기고 결과를 JSON으로 돌려준다. HTTP 상태 코드와 오류 형식을 이 파일에서 관리하면 금액 계산 코드가 HTTP에 의존하지 않는다. |
| 애플리케이션 | [CartQueryService.java](../src/main/java/com/teamon5/livepick/cart/application/CartQueryService.java) | 회원의 항목, 스토어, 상품, 쿠폰을 읽는 순서를 정한다. 이 클래스 안의 `QueryPort`는 조회에 필요한 네 가지 읽기 동작을 정의한다. 서비스는 이 인터페이스를 통해 데이터에 접근한다. |
| 도메인 | [CartReadModel.java](../src/main/java/com/teamon5/livepick/cart/domain/CartReadModel.java) | 품절과 선택 여부를 판단하고 배송비·할인·예정액을 계산한다. 순수 Java로 작성해 회원 인증이나 MySQL 서버를 준비할 필요 없이 계산을 테스트할 수 있다. |
| 인프라 | [CartQueryStore.java](../src/main/java/com/teamon5/livepick/cart/infrastructure/CartQueryStore.java), [CartSecurity.java](../src/main/java/com/teamon5/livepick/cart/infrastructure/CartSecurity.java) | 저장 클래스가 `QueryPort`를 구현해 MySQL에서 정보를 읽는다. 보안 설정은 토큰의 서명·발급자·대상·유효성을 검증한다. SQL 또는 인증 방식이 바뀔 때 해당 구현 파일에서 수정할 수 있다. |

## 클린 아키텍처와 의존 방향

네 계층은 요청을 받는 일, 실행 순서를 정하는 일, 업무 규칙을 계산하는 일, 외부 기술과 연결하는 일을 맡는다. 클린 아키텍처에서는 **안쪽 규칙이 바깥 기술을 직접 참조하지 않도록** 의존 방향을 정한다.

```text
요청 흐름
브라우저 → 컨트롤러 → 조회 서비스 → 조회 포트 → MySQL 조회 구현
                          └──────→ 도메인 계산 → 응답

코드 의존 방향
컨트롤러 → 조회 서비스 → 도메인
MySQL 조회 구현 → 조회 서비스가 정의한 조회 포트
```

처음에는 조회 서비스가 MySQL 조회 클래스를 직접 참조했다. 포트를 적용하면 서비스는 “회원의 항목을 읽어 달라”고 요청하고, Spring이 그 인터페이스를 구현한 MySQL 어댑터를 연결한다. 이 범위에서 애플리케이션의 Spring 트랜잭션 애너테이션은 DB 읽기 경계를 정하며, 도메인 계산은 Spring 없이 동작한다.

## 요청 한 번을 따라가기

1. 브라우저가 Bearer 토큰과 함께 `GET /api/v1/cart`를 보낸다. 서버는 검증된 토큰의 회원 UUID를 사용한다. SQL도 해당 UUID로 데이터를 제한한다.
2. 조회 서비스가 장바구니 행을 읽고 상품 옵션 ID를 모아 가격·재고를 조회한다. 상품마다 별도 SQL을 실행하는 횟수를 줄이기 위해 옵션 목록을 한 번에 보낸다. 스토어별 배송 정책과 회원 보유 쿠폰도 읽는다.
3. 도메인이 구매 가능한 선택 행에 대해 판매가 × 수량을 합한다. 스토어별 무료배송 기준을 적용하고, 조건을 충족하는 쿠폰의 할인액을 계산한다.
4. 컨트롤러가 상품 행과 스토어별 요약을 함께 반환한다. 프론트는 같은 응답으로 체크박스, 품절 표시, 오른쪽 결제 예정액을 그린다.

예를 들어 10,000원 셔츠 2개를 선택하고 배송비가 3,000원이면 예정액은 23,000원이다. 화면에 체크됐던 품절 옵션이 함께 있어도 선택 상품 건수와 금액 계산에서는 제외한다. 빈 장바구니는 빈 스토어 목록과 0원을 반환한다.

## 왜 이 기술을 사용했나

- **JdbcClient**는 상품·옵션·재고의 조인과 조회 조건을 SQL에서 명확히 표현한다. 회원 ID를 바인딩 파라미터로 전달한다. 프로젝트가 이미 갖고 있던 Spring JDBC 의존성을 사용한다.
- **읽기 전용 트랜잭션**은 조회에 필요한 작업의 경계를 한 곳에 둔다. 장바구니 조회 과정에서 재고나 쿠폰을 변경하는 작업은 없다.
- **도메인 테스트와 시작 테스트**로 빈 목록, 품절 상품을 제외한 합계, 앱 구성 오류를 찾는다. 개발 MySQL에서 확인하려면 [스키마](sql/cart-schema.sql), 스토어별 배송 정책, 팀 JWT 설정, 실제 카탈로그 데이터가 필요하다. 라이브 특가는 방송 컨텍스트를 전달하는 데이터 계약이 확정되면 연동한다.

커밋 전 전체 테스트는 `./gradlew test --rerun-tasks`로 실행한다. Windows에서는 `.\gradlew.bat test --rerun-tasks`를 사용한다.

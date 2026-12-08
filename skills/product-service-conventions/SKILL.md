---
name: product-service-conventions
description: product-service의 Java/Spring 코드 작성과 리뷰에 사용한다. 계층·네이밍·Lombok·DTO, 외부 API UUID, 페이징·조회 성능, 도메인 의존성, 내부 API·Kafka 및 팀 GitHub·스크럼 규칙을 적용한다.
---

# product-service 팀 컨벤션

## 상품 도메인 구현과 리뷰

- Java 코드를 작성하거나 리뷰할 때 [Java 코드 스타일과 도메인 구조](references/java-style.md)를 읽는다. 프로젝트의 기본 패키지는 `com.teamon5.livepick`이다.
- 외부 API의 식별자, 목록 조회, 검색·정렬을 다룰 때 [UUID와 조회 규칙](references/api-data-access.md)을 읽는다.
- 상품 기능은 확정된 API·DB 명세와 Gateway 라우팅을 먼저 확인한다. 현재 브랜치의 구현과 합의된 명세를 기준으로 작업한다. 다른 브랜치의 문서와 코드는 기존 작업을 파악하는 참고 자료로 사용한다.
- [상품 API·공통 모듈·서비스 연동](references/product-api.md)에서 담당 범위, 공통 모듈 확인 절차, 에러 및 연동 규칙을 확인한다.

## Git과 GitHub

- `main`은 배포 브랜치, `develop`은 통합 개발 브랜치다. 작업 브랜치는 `develop`에서 분기하고 PR을 `develop`으로 올린다. 배포 변경은 PR을 통해 `main`에 반영한다. `main`과 `develop`에 직접 푸시하지 않는다.
- 커밋, push, PR 생성, merge는 개발자가 각 작업을 명시적으로 요청했을 때만 한다. 커밋 전에는 테스트와 변경 파일 표 확인이 필요하며, 머지 전에는 지정 리뷰자의 승인이 필요하다.
- PR은 파일 20개 이하와 추가·삭제 합계 300줄 이하를 모두 지킨다. 규모를 넘는 기능은 PR stack으로 나눈다.
- 작업 순서, 커밋·PR 검수, 토큰 집계와 배포 조건은 [GitHub 작업 규칙과 템플릿](references/github.md)을 따른다.

## 스크럼

- 오전 스크럼에서 각자 맡은 리뷰자를 지정하고, 구현 내용을 설명한다. 리뷰자는 피드백을 주고 승인 여부를 결정한다.
- 작성자는 개발까지 책임지고, 지정 리뷰자는 이후 검토, 승인과 머지 판단을 책임진다.
- 집중 개발 40분과 휴식 20분을 한 주기로 운영한다.
- 오류나 어려운 문제에 30분을 썼으면 시도한 방법과 현재 장애물을 정리해 팀에 도움을 요청한다.
- 오후 스크럼에서 작업 항목을 확인하고 트러블슈팅을 회고한다.
- 스크럼 준비나 AI 활용 내역 확인에 필요하면 [팀 AI 도구 목록](references/team-ai.md)을 참고한다.

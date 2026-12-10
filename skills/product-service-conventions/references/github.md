    # Git, PR, 배포

- 작업 순서는 이슈 → 브랜치 → 구현 → 테스트 → 커밋 → push → PR이다. 커밋, push, PR 생성과 merge는 각 작업을 개발자가 명시적으로 요청했을 때만 한다.
- 이슈 생성 시 요청자를 담당자로 지정하고 조직의 **O(N) 개발 프로젝트**에 연결한다.
- 브랜치는 `{타입}/#{이슈번호}-{이름}` 형식이다. 예시는 `feat/#10-product-register`다. 타입은 `feat`, `fix`, `chore`, `docs`, `refactor`, `style`, `test`, `ci` 등 변경 성격에 맞춰 선택한다.
- 커밋 메시지는 `{타입} : {한글 메시지} (#{이슈번호})` 형식이다. 예시는 `feat : 상품 기본 정보 등록 API 추가 (#10)`다.
- PR에 해당 이슈를 연결한다. PR이 이슈를 완료하고 저장소 기본 브랜치를 대상으로 하면 본문에 `Closes #이슈번호`를 사용한다. 연결된 이슈는 기본 브랜치로 머지될 때 자동으로 닫힌다. [GitHub 공식 문서](https://docs.github.com/en/issues/tracking-your-work-with-issues/using-issues/linking-a-pull-request-to-an-issue)
- 지정 리뷰자는 PR의 **Files changed → Review changes**에서 검토 결과를 제출한다. 수정이 필요하면 **Request changes**, 승인할 수 있으면 **Approve**를 선택한다. 머지 전 지정 리뷰자의 승인 상태를 확인한다.

## 커밋 전 검수

1. 테스트를 `./gradlew test --rerun-tasks`로 실행한다. Windows PowerShell에서는 `.\gradlew.bat test --rerun-tasks`를 사용한다. 테스트가 통과해야 커밋할 수 있다.
2. 변경 파일에서 AI 작성 표식, 장식용 주석과 이모지, 과도하거나 중복된 설명, TODO/FIXME, 임시 코드, 디버깅 출력, 미사용 import와 작업 범위 밖 변경을 확인한다.
3. TODO/FIXME가 있으면 파일·라인과 내용을 먼저 보고한다. 개발자가 결정할 때까지 해당 주석을 그대로 둔다.
4. 커밋할 파일을 번호, 파일, 상태(추가·수정·삭제), 변경 내용 열을 가진 표로 먼저 보여준다. 개발자가 표를 확인한 뒤 커밋한다.

## PR 작성

- 이슈별 작업 브랜치에서 `develop`으로 PR 하나를 올린다. 기능별 변경은 커밋으로 구분한다.
- `summary`는 작업 목적을 한 문장으로 쓰고, `changes`는 주요 변경만 짧은 불릿으로 정리한다.
- `background (or etc.)`에는 이슈 연결과 리뷰에 필요한 전제나 설정만 적는다. 검증은 실행한 항목과 결과를 함께 기록한다.
- 같은 설명을 여러 섹션에서 반복하지 않는다. 파일별 변경 이력과 구현 과정은 커밋과 diff에서 확인할 수 있게 한다.

## 배포

| 워크플로우 | 실행 조건 | 동작 |
| --- | --- | --- |
| `ci.yml` | 워크플로우에 지정된 작업 브랜치 push, `develop`·`main` 대상 PR | `./gradlew clean build --no-daemon` |
| `deploy-dev.yml` | `develop` push | self-hosted 러너가 bootJar를 빌드하고 개발 Compose로 배포 |
| `deploy-prod.yml` | `main` push | bootJar 빌드, Docker 이미지 push, EC2 배포 |

- 배포 없는 운영 반영을 명시적으로 요청받으면 팀의 `[skip ci]` 규칙을 적용하기 전에 실제 워크플로우에 해당 방식이 적용되는지 확인한다. 현재 운영 YAML에는 별도 `[skip ci]` 조건이 없으므로 배포 생략을 가정하지 않는다.
- 서버 공용 Compose는 인프라 저장소의 계약과 실제 배포 워크플로우를 확인한다. 현재 워크플로우가 참조하는 서비스별 Compose 파일도 함께 확인한다.

## AI 사용량 기록

- PR의 AI 작업, 개발자 작업, 검증 및 리뷰, 토큰 사용량을 모두 실제 기록으로 채운다.
- Claude 사용량은 `~/.claude/projects/<프로젝트>/<세션ID>.jsonl`에서 해당 기능 요청 이후의 assistant 메시지 `usage`를 메시지 ID로 중복 제거해 집계한다. 다른 도구는 실제 사용량 기록을 사용한다.
- 입력, 출력, 캐시 쓰기, 캐시 읽기를 집계한다. 제공자가 입력 합계에 캐시 토큰을 포함한 경우 중복 합산을 피한다. 확인 가능한 기록이 없으면 `미확인`으로 표시한다.

## 이슈 템플릿

```markdown
---
name: 이슈 추가
about: 이슈를 생성합니다.
title: "[Feat] "
labels: ''
assignees: ''
---

### summary
-

### tasks
- [ ]
- [ ]
```

## PR 템플릿

```markdown
### summary
> 변경 목적을 한 문장으로 작성합니다.

### changes
- 리뷰할 주요 변경

### background (or etc.)
- 관련 이슈와 리뷰에 필요한 전제

### AI 활용 내역
> AI가 담당한 작업과 개발자가 직접 수행한 작업을 간략히 작성합니다.

- **AI 작업:**
- **개발자 작업:**
- **검증 및 리뷰:**
- **토큰 사용량:**

  | 구분 | 토큰 |
  | --- | --- |
  | 입력 | |
  | 출력 | |
  | 캐시 쓰기 | |
  | 캐시 읽기 | |
  | **합계** | |
```

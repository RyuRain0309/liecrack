# CLAUDE.md

웹 멀티플레이 추리 게임. 기획과 확정 사항은 `docs/SPEC.md` (10장 "확정 사항"이 본문보다 우선).
현재 **2단계 + 혼자 하기**(플레이어 1명 + 봇, 내부자 거짓 보고와 이의 제기) — 다음은 3단계(방 코드, WebSocket, 다인 접속). 진행 상황은 SPEC.md 8장에 갱신한다.

## 규칙
- 한 번에 한 단계만 구현한다. 다음 단계 코드를 미리 만들지 않는다.
- 모호한 규칙은 임의로 정하지 말고 사용자에게 묻거나 SPEC.md 10장 "남은 TODO"에 남긴다.
- 서버가 진실의 원천. 사건의 `truth`/`clues`/`solutionPath`는 클라이언트에 보내지 않는다(공개는 `meta`, `intro`만).
- 각 단계 끝에 README의 실행/테스트 방법을 갱신하고 단위 테스트를 추가한다.
- `scenario` 패키지(model/validation/reader/catalog)와 `game`의 `Game`/`GameViewMapper`는 Spring 의존 없이 유지한다. Spring 연결은 `ScenarioRegistry`, `GameService`, `web`에서만.
- 클라이언트로 나가는 데이터는 `GameView`를 거친다. 새 필드를 추가하면 `LeakCheck`가 통과하는지 확인한다. 내부자 정체와 거짓 여부(`SharedEntry.falseVersion`)는 REVEAL 전까지 내보내지 않는다.
- 사건 데이터나 봇·AP 규칙을 바꾸면 `SamplePlaythroughTest`의 성공률 출력을 확인한다(밸런스 지표).
- 새 검증 규칙은 `IssueCode`에 추가하고 README "검증 규칙" 표와 `CaseValidatorTest`/`MapValidatorTest`에 함께 반영한다.
- 프론트엔드 UI를 만들거나 크게 바꾼 뒤에는 `kill-ai-slop` 스킬로 점검하고(스캐너 + 실제 화면 확인) 결과를 보고한다.
- 의미 있는 작업 단위(예: 모델, 검증기, 데이터, 테스트, 문서)가 끝날 때마다 `main`에 커밋한다. 커밋 메시지는 한국어. 원격이 없으므로 push하지 않는다.

## 명령
- 백엔드 테스트: `cd backend && ./gradlew test`
- 백엔드 실행: `cd backend && ./gradlew bootRun` (:8080)
- 프론트: `cd frontend && npm run dev` (:5173, /api → :8080) / `npm run build` / `npm run lint`
- 전체: `docker compose up --build` (:3000)

## 스택
Spring Boot 4.2 (Java 21, Jackson 3 = `tools.jackson.*`, 어노테이션은 `com.fasterxml.jackson.annotation`), networknt json-schema-validator 3.x, React 19 + TypeScript + Vite.

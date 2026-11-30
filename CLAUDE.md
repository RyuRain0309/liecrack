# CLAUDE.md

**거짓의 틈**(liecrack, 패키지 `kr.liecrack`). 싱글 탐정 추리 게임: 조사, 감정 의뢰, 용의자 증언의 모순 지적, 범인 입증. 자유 질문은 AI(Claude)가 인물을 연기한다.
기획과 확정 사항은 `docs/SPEC.md` (10장 "확정 사항"이 본문보다 우선). 현재 **3단계 완료**(싱글 전환). 4단계 이후는 플레이테스트 뒤 사용자와 정한다. 진행 상황은 SPEC.md 8장에 갱신한다.

## 규칙
- 한 번에 한 단계만 구현한다. 다음 단계 코드를 미리 만들지 않는다.
- 모호한 규칙은 임의로 정하지 말고 사용자에게 묻거나 SPEC.md 10장 "남은 TODO"에 남긴다.
- 서버가 진실의 원천. 진상(`truth`), 모순 정답(`contradictions`), 인물의 `persona`, 아직 얻지 않은 단서는 클라이언트에 보내지 않는다. 판정(모순·감정·입증)은 항상 사건 데이터로 서버가 한다. AI는 판정하지 않는다.
- 각 단계 끝에 README의 실행/테스트 방법을 갱신하고 단위 테스트를 추가한다.
- `scenario` 패키지, `game`의 `Game`/`GameViewMapper`, `ai`의 `PromptBuilder`/`ClaudeVoice`는 Spring 의존 없이 유지한다. Spring 연결은 `ScenarioRegistry`, `GameService`, `AiConfig`, `web`에서만.
- 클라이언트로 나가는 데이터는 `GameView`를 거친다. 새 필드를 추가하면 `LeakCheck`(`PlaythroughLeakTest`)가 통과하는지 확인한다. 증언이 거짓인지는 깨지기 전까지 내보내지 않는다.
- AI 프롬프트에는 그 인물이 이미 한 말과 지금 털어놓을 수 있는 말만 넣는다. 프롬프트 재료를 바꾸면 `PromptBuilderTest`의 유출 검사를 확인한다. API 키는 환경 변수로만, 로그·응답·커밋에 남기지 않는다.
- 사건 데이터나 규칙을 바꾸면 `SamplePlaythroughTest`(두 사건을 신뢰도 손실 없이 해결)와 `SampleScenariosTest`(오류·경고 0, 결정적 증거 단계)를 확인한다. 새 사건은 `docs/STORY_GUIDE.md`의 체크리스트를 따른다.
- 새 검증 규칙은 `IssueCode`에 추가하고 README "검증 규칙" 표와 `CaseValidatorTest`/`MapValidatorTest`에 함께 반영한다.
- 구매 에셋(`/assets`)은 라이선스상 커밋하지 않는다. 화면에 쓰는 파일은 `frontend/src/world/look.ts`에서 정하고 `frontend/scripts/gen-assets.py`로 `assets.ts` 목록을 만들어 그 파일만 빌드에 들어가게 한다.
- 화면의 색·글꼴·창 모양 기준은 `frontend/src/index.css` 머리 주석(어두운 호두나무 테마, 탐정 스프라이트에서 뽑은 색, 도트 글꼴은 설계 크기의 정수배). 도트 글꼴(갈무리, OFL)은 `frontend/src/fonts/`에 줄인 파일로 둔다.
- 프론트엔드 UI를 만들거나 크게 바꾼 뒤에는 `kill-ai-slop` 스킬로 점검하고(스캐너 + 실제 화면 확인) 결과를 보고한다.
- 사용자가 짚은 맵·소품·화면 의견은 `docs/DESIGN_NOTES.md`(디자인 참고사항)에 모은다. 방·소품을 넣거나 화면을 바꾸기 전에 읽고, 새 의견이 나오면 더한다.
- 작업마다 `main`에서 브랜치(`feat/…`, `fix/…`, `infra/…`, `docs/…`)를 만들고, 의미 있는 작업 단위(예: 모델, 검증기, 데이터, 테스트, 문서)가 끝날 때마다 그 브랜치에 커밋한다. 커밋 메시지·PR 설명은 한국어. 원격은 GitHub `RyuRain0309/liecrack`(공개, MIT). 작업이 끝나면 브랜치를 push하고 PR을 연다. `main`에 직접 커밋·push하지 않는다. `main` 병합은 배포를 일으키므로 사용자가 승인한 뒤에만 한다. 공개 저장소이므로 키·`.env`·구매 에셋과 그 파생물이 커밋에 들어가지 않게 매번 확인한다.

## 명령
- 백엔드 테스트: `cd backend && ./gradlew test`
- 백엔드 실행: `cd backend && ./gradlew bootRun` (:8080, 셸에 `BAZE_API_KEY`(우선) 또는 `ANTHROPIC_API_KEY`가 있으면 자유 질문 켜짐. `SPRING_PROFILES_ACTIVE=prod`(배포)면 BAZE는 보지 않고 `ANTHROPIC_API_KEY`로 Anthropic API에만)
- 프론트: `cd frontend && npm run dev` (:5173, /api → :8080) / `npm run build` / `npm run lint`
- 백엔드(도커, 배포와 같은 이미지): `docker build -t liecrack-backend backend && docker run --rm -p 8080:8080 --env-file .env liecrack-backend` (키는 루트 `.env`). 화면은 도커 없이 `npm run dev`

## 주의
- Jackson 3(`tools.jackson.*`)을 쓰지만 어노테이션은 `com.fasterxml.jackson.annotation`. anthropic-java는 내부적으로 Jackson 2를 쓴다.
- Spring AI는 자동 설정(starter)을 쓰지 않고 `AiConfig`에서 직접 만든다.

# HonestInvestigator (가칭)

4~5명이 맵을 돌아다니며 직업별로 다른 단서를 모으고, 리포트와 회의를 반복해 범인을 지목하는 웹 멀티플레이 추리 게임.
수사팀 중 한 명은 매수된 내부자다. 기획은 [docs/SPEC.md](docs/SPEC.md) (10장 "확정 사항"이 우선).

**현재 단계: 1단계 완료** — 시나리오(맵/사건) 스키마, 검증기, 샘플 맵 1개 + 사건 2개.

## 구조

```
backend/    Spring Boot 4 (Java 21, Gradle)
  src/main/java/kr/honestinvestigator/
    scenario/model/        맵/사건 레코드
    scenario/validation/   MapValidator, CaseValidator, ClueReachability, IssueCode
    scenario/              ScenarioReader(JSON+스키마), ScenarioCatalog, ScenarioRegistry(기동 시 로드)
    web/                   GET /api/health
  src/main/resources/scenarios/
    schema/                map.schema.json, case.schema.json (JSON Schema 2020-12)
    maps/                  cruise_01.json
    cases/                 case_001.json, case_002.json
frontend/   React + TypeScript + Vite (현재는 백엔드 연결 확인 페이지 1개)
docker-compose.yml
```

## 실행

### Docker (전체)
```bash
docker compose up --build
# http://localhost:3000  → "백엔드 UP · 맵 1개 · 사건 2개"
# http://localhost:8080/api/health
```

### Docker (각각 단독)
```bash
docker build -t hi-backend backend && docker run -p 8080:8080 hi-backend
docker build -t hi-frontend frontend && docker run -p 3000:80 -e BACKEND_URL=http://host.docker.internal:8080 hi-frontend
```
프론트만 띄우면 페이지는 뜨고 `/api` 요청만 502가 난다.

### 로컬 개발
```bash
cd backend && ./gradlew bootRun          # :8080 (JDK 21 필요)
cd frontend && npm install && npm run dev # :5173, /api 는 :8080 으로 프록시
```

## 테스트

```bash
cd backend && ./gradlew test
```

| 테스트 | 내용 |
|---|---|
| `SampleScenariosTest` | **1단계 완료 기준.** 샘플 맵/사건 전체가 오류·경고 없이 통과, 연계 단서의 도달 라운드 확인 |
| `ScenarioReaderTest` | JSON 문법/스키마 위반 검출, 샘플 파일의 스키마 준수, 생략 필드 기본값 |
| `MapValidatorTest` | 맵 규칙마다 하나씩 깨뜨려 코드 확인 |
| `CaseValidatorTest` | 사건 규칙마다 하나씩 깨뜨려 코드 확인 (`fixtures/tiny` 최소 사건 기반) |
| `ClueReachabilityTest` | 연계 해금 라운드 계산(같은 직업/다른 직업/fromRound/순환) |
| `ScenarioRegistryTest` | 폴더 로드, 오류 시 기동 실패, 파일 간 id 중복 |
| `HealthControllerTest` | Spring 컨텍스트 기동 + health 응답 |

시나리오에 ERROR가 하나라도 있으면 **서버가 기동하지 않는다.** 잘못된 파일로 띄워 보려면:
```bash
cd backend && ./gradlew bootJar
java -jar build/libs/app.jar --scenarios.location=file:src/test/resources/fixtures/broken
# → IllegalStateException: 시나리오 검증 실패 ... [ERROR] CASE_UNKNOWN_POINT @ clues[k2].source.pointId ...
```

---

## 시나리오 작성 가이드

시나리오 = **맵**(무대, 재사용) + **사건**(이야기, 맵을 참조). 파일을 `scenarios/maps/`, `scenarios/cases/`에 넣으면 기동 시 자동으로 읽고 검증한다.
각 파일 첫 줄의 `"$schema": "../schema/....schema.json"`을 두면 VS Code 등에서 자동완성과 오류 표시가 된다.
id는 모두 영문 소문자 snake_case (`^[a-z][a-z0-9_]*$`), 텍스트는 한국어.

### 맵 (`maps/*.json`)

| 필드 | 설명 |
|---|---|
| `mapId`, `name`, `description` | |
| `startRoomId` | 모두가 시작하는 방 |
| `jobs[]` | 수사팀 직업 `{jobId, name, description}`. **개수 = 플레이 인원(4~5)** |
| `rooms[].adjacent` | 1 AP로 이동 가능한 방. **양방향으로 적는다** |
| `rooms[].investigationPoints[]` | `{pointId, name, description, jobs}`. `jobs`에 있는 직업에게만 보이고 조사할 수 있다. `pointId`는 맵 전체에서 유일 |

### 사건 (`cases/*.json`) — 서버 전용. 클라이언트에는 `meta`, `intro`만 공개

| 필드 | 설명 |
|---|---|
| `meta` | `title`, `summary`(선택 화면용, 스포일러 금지), `difficulty`(1~5), `estMinutes`, `rounds`(조사→리포트→회의 반복 수) |
| `intro` | 게임 시작 때 전원에게 보여 줄 사건 개요 |
| `victim` | `name`, `description`, `foundAtPointId`(맵의 조사 포인트) |
| `suspects[]` | 용의자 NPC. `npcId`, `name`, `description`(공개 프로필), `roomId`(조사 중 머무는 방), `alibi`, `lies[]`, `secrets[]` |
| `truth` | `culpritNpcId`, `motiveId`, `methodId`, `timeline[]`(`time` HH:MM, `npcId`/`roomId` 선택, `event`) |
| `motiveOptions[]`, `methodOptions[]` | 최종 투표 객관식 `{id, text}`. 각 2개 이상, 정답 id 포함 |
| `clues[]` | 아래 참고 |
| `solutionPath[]` | 범인에 도달하는 핵심 단서 id |

**단서 (`clues[]`)**

| 필드 | 설명 |
|---|---|
| `source` | `{ "type": "POINT", "pointId": ... }` 또는 `{ "type": "NPC", "npcId": ... }` (그 NPC와 대화) |
| `revealedTo` | 이 단서를 얻는 직업. POINT 단서는 그 포인트의 `jobs` 안에서만 고를 수 있다 |
| `text` | 단서 내용 |
| `unlock` | 선택. `requires`: 이 단서들을 모두 **알아야** 조사 가능. `fromRound`: 이 라운드부터 (기본 1) |
| `pointsTo` | 의심을 향하게 하는 NPC id 또는 `null` |
| `isRedHerring` | 함정 단서 여부 (생략 시 false) |

**연계 해금 규칙.** 선행 단서를 "안다" = 본인이 직접 발견했거나, 다른 사람이 리포트로 공유했다.
리포트는 라운드 끝에 공개되므로, 다른 직업이 찾은 단서에 이어지는 조사는 **다음 라운드**부터 가능하다.
검증기는 이 규칙으로 각 단서의 **최소 도달 라운드**를 계산한다(AP 소모와 내부자의 은닉은 고려하지 않는 낙관적 하한).

```
case_002 예시
R1  선의/형사: 계단 아래 시신 조사 → c2_cause_of_death
R2  통신사/객실 매니저: (공유받음) 기관실 내선 통화 기록 → c2_lure_call
R3  형사/보안책임자: (공유받음) 공구함 장갑 → c2_grease_glove
R4  선의/객실 매니저: (공유받음) 진료 일지의 손 상처 → c2_infirmary_hand
```

### 검증 규칙

ERROR가 있으면 기동 실패, WARNING은 로그만 남긴다. 코드는 `IssueCode` enum과 같다.

| 코드 | 수준 | 의미 |
|---|---|---|
| `PARSE_ERROR` | ERROR | JSON 문법 오류 |
| `SCHEMA_VIOLATION` | ERROR | 스키마 위반(필수 필드, 타입, id 형식, 알 수 없는 필드, 빈 `revealedTo` 등) |
| `CATALOG_DUPLICATE_ID` | ERROR | 여러 파일에 같은 `mapId`/`caseId` |
| `MAP_JOB_COUNT` | ERROR | 직업 수가 4~5가 아님 |
| `MAP_DUPLICATE_ID` | ERROR | job/room/point id 중복 |
| `MAP_UNKNOWN_START_ROOM` | ERROR | 시작 방이 없음 |
| `MAP_UNKNOWN_ADJACENT_ROOM` | ERROR | 없는 방과 인접 |
| `MAP_SELF_ADJACENT` | ERROR | 자기 자신과 인접 |
| `MAP_ADJACENCY_NOT_SYMMETRIC` | ERROR | A→B만 있고 B→A가 없음 |
| `MAP_ROOM_UNREACHABLE` | ERROR | 시작 방에서 갈 수 없는 방 |
| `MAP_UNKNOWN_JOB` | ERROR | 조사 포인트가 없는 직업을 참조 |
| `MAP_JOB_WITHOUT_POINT` | WARNING | 조사할 포인트가 하나도 없는 직업 |
| `CASE_UNKNOWN_MAP` | ERROR | 없는 맵 참조 |
| `CASE_DUPLICATE_ID` | ERROR | clue/npc/선택지 id 중복 |
| `CASE_UNKNOWN_POINT` / `_NPC` / `_ROOM` / `_JOB` / `_CLUE` | ERROR | 없는 포인트/NPC/방/직업/단서 참조 |
| `CASE_JOB_CANNOT_INVESTIGATE_POINT` | ERROR | `revealedTo` 직업이 그 포인트를 조사할 수 없음 |
| `CASE_UNLOCK_CYCLE` | ERROR | `requires` 순환 |
| `CASE_FROM_ROUND_OUT_OF_RANGE` | ERROR | `fromRound` > `rounds` |
| `CASE_UNKNOWN_OPTION` | ERROR | 정답 동기/수법이 선택지에 없음 |
| `CASE_TOO_FEW_OPTIONS` | ERROR | 선택지 2개 미만 |
| `CASE_SOLUTION_DUPLICATE` | ERROR | `solutionPath` 중복 |
| `CASE_SOLUTION_RED_HERRING` | ERROR | `solutionPath`에 레드헤링 |
| `CASE_SOLUTION_TOO_FEW_JOBS` | ERROR | 핵심 단서를 보는 직업이 2개 미만 |
| `CASE_SOLUTION_NOT_POINTING_CULPRIT` | ERROR | 범인을 가리키는 핵심 단서가 없음 |
| `CASE_SOLUTION_POINTS_ELSEWHERE` | ERROR | 핵심 단서가 범인 아닌 사람을 가리킴 |
| `CASE_CLUE_UNREACHABLE` | ERROR | 어떤 순서로도 얻을 수 없는 단서 |
| `CASE_SOLUTION_TOO_LATE` | ERROR | 핵심 단서의 최소 도달 라운드 > `rounds` |
| `CASE_JOB_WITHOUT_CLUE` | ERROR | 받을 단서가 하나도 없는 직업 |
| `CASE_JOB_WITHOUT_SOLUTION_CLUE` | WARNING | 핵심 단서를 하나도 못 보는 직업 |

구조 검사(필수 필드·타입·형식)는 JSON Schema가, 참조·게임 규칙 검사는 Java 검증기가 맡는다. 스키마를 통과하지 못한 파일은 Java 검증을 건너뛴다.

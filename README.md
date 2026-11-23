# HonestInvestigator (가칭)

4~5명이 맵을 돌아다니며 직업별로 다른 단서를 모으고, 리포트와 회의를 반복해 범인을 지목하는 웹 멀티플레이 추리 게임.
수사팀 중 한 명은 매수된 내부자다. 기획은 [docs/SPEC.md](docs/SPEC.md) (10장 "확정 사항"이 우선).

**현재 단계: 2단계 완료** — 1인 핫시트 텍스트 프로토타입. 사건 하나를 처음부터 최종 지목까지 플레이할 수 있다.
(1단계: 시나리오 스키마, 검증기, 샘플 맵 1개 + 사건 2개)

## 구조

```
backend/    Spring Boot 4 (Java 21, Gradle)
  src/main/java/kr/honestinvestigator/
    scenario/model/        맵/사건 레코드
    scenario/validation/   MapValidator, CaseValidator, ClueReachability, IssueCode
    scenario/              ScenarioReader(JSON+스키마), ScenarioCatalog, ScenarioRegistry(기동 시 로드)
    game/                  Game(규칙·상태), GamePhase(상태 머신), GameService(메모리 보관)
    game/view/             GameView: 지금 차례인 직업이 알아도 되는 정보만 담은 화면 데이터
    web/                   REST API (/api/cases, /api/games, /api/health)
  src/main/resources/scenarios/
    schema/                map.schema.json, case.schema.json (JSON Schema 2020-12)
    maps/                  cruise_01.json
    cases/                 case_001.json, case_002.json
frontend/   React + TypeScript + Vite
  src/screens/             사건 선택, 소개, 넘겨주기, 조사, 리포트, 리포트 공개, 최종 지목, 결과
docker-compose.yml
```

## 실행

### Docker (전체)
```bash
docker compose up --build
# http://localhost:3000  → 사건 선택 화면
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
8080이 이미 쓰이고 있으면(예: `docker compose`로 띄운 스택) 백엔드를 다른 포트로 띄우고 프록시 대상을 바꾼다:
```bash
java -jar backend/build/libs/app.jar --server.port=18080
cd frontend && API_TARGET=http://localhost:18080 npm run dev -- --port 5181
```

## 플레이 방법 (2단계: 1인 핫시트)

한 화면을 돌려 가며 직업(맵에 정의된 5명)마다 차례로 플레이한다. 혼자 다섯 직업을 다 해도 되고, 여럿이 노트북을 돌려 써도 된다.

1. 사건을 고르고 소개(피해자, 용의자, 수사팀)를 읽는다.
2. **조사:** 직업 순서대로 한 명씩. 차례가 바뀔 때마다 넘겨주기 화면이 나와 이전 직업의 정보를 가린다.
   화면은 **배 평면도**다. 방 안에 **내 직업이 조사할 수 있는 지점**과 인물이 보인다.
   - 이동은 무료: 방 이름을 누르면 그 방으로, 지점·인물을 누르면 그곳으로 가서 고른다. 지나간 경로는 기록에 남는다.
   - 행동은 라운드당 3번, 조사와 대화에만 쓴다. 고른 뒤 오른쪽 상세의 버튼으로 실행한다.
   - 인물에게는 **직업마다 다른 질문**(형사 "알리바이 추궁", 선의 "몸 상태 문진" …)을 하고, 인물은 직업마다 다른 답을 한다.
     정보가 되는 답은 단서로 수첩에 들어가 리포트로 공유할 수 있다.
   - 라운드마다 모두 시작 방(중앙 로비)에서 다시 출발한다.
3. **리포트:** 라운드가 끝나면 직업마다 공유할 단서를 고른다. 모두 제출하면 한꺼번에 공개되고, 공개된 단서는 모든 직업이 안다.
   공유된 단서 덕분에 다시 볼 거리가 생긴 곳은 "새로 볼 것이 있다"로 표시된다.
4. 마지막 라운드 뒤 **최종 지목:** 공유된 단서를 보고 범인·동기·수법을 고른다. 범인을 맞히면 수사팀 승리, 동기·수법은 보너스.
5. **결과:** 정답, 실제 타임라인, 핵심 단서가 몇 라운드에 공유됐는지(또는 끝내 공유되지 않았는지)를 보여 준다.

새로고침해도 진행 중인 게임으로 돌아온다. 게임은 서버 메모리에만 있으므로 서버를 재시작하면 사라진다.

## API

모든 게임 행동은 **지금 차례인 직업**으로 처리되며 응답은 그 시점의 화면 데이터(`GameView`)다. 규칙 위반은 `400 {code, message}`.

| 메서드 | 경로 | 본문 |
|---|---|---|
| GET | `/api/cases` | 사건 목록(meta만) |
| POST | `/api/games` | `{caseId}` → 새 게임 |
| GET | `/api/games/{id}` | |
| POST | `/api/games/{id}/start` | |
| POST | `/api/games/{id}/move` | `{roomId}` — 어느 방이든, 행동 소모 없음 |
| POST | `/api/games/{id}/investigate` | `{pointId}` |
| POST | `/api/games/{id}/talk` | `{npcId}` — 그 직업의 질문, 행동 1 |
| POST | `/api/games/{id}/end-turn` | |
| POST | `/api/games/{id}/report` | `{clueIds}` |
| POST | `/api/games/{id}/accuse` | `{culpritNpcId, motiveId, methodId}` |

## 테스트

```bash
cd backend && ./gradlew test
```

| 테스트 | 내용 |
|---|---|
| `SamplePlaythroughTest` | **2단계 완료 기준.** 샘플 사건 2개를 라운드당 3 AP(이동 무료)로 끝까지 풀고, 매 행동 뒤 화면 유출 검사 |
| `GameTest`, `GamePhaseTest` | 이동 경로·조사·직업별 질문/답변·AP·차례·리포트 공개·연계 해금·지목, 페이즈 전이 규칙 |
| `GameViewMapperTest` | 평면도·직업별 화면 데이터 구성 + 유출 검사(`LeakCheck`: 모르는 단서, 진실, 비밀이 화면에 없는지) |
| `GameControllerTest` | REST API, 오류 코드, 사건 목록에 비공개 정보가 없는지 |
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
| `jobs[]` | 수사팀 직업 `{jobId, name, description, interview}`. **개수 = 플레이 인원(4~5)** |
| `jobs[].interview` | `{label, question}`: 대화 버튼 문구(예: "알리바이 추궁")와 그 직업이 인물에게 묻는 말. 사건과 무관하게 쓴다 |
| `rooms[].adjacent` | 바로 이어진 방. **양방향으로 적는다.** 이동 경로 계산에 쓴다 |
| `rooms[].layout` | `{x, y, w, h}`: 평면도 격자 위 위치와 크기(칸). 겹치면 안 되고, 인접한 방은 변이 맞닿게 둔다 |
| `rooms[].investigationPoints[]` | `{pointId, name, description, jobs}`. `jobs`에 있는 직업에게만 보이고 조사할 수 있다. `pointId`는 맵 전체에서 유일 |

### 사건 (`cases/*.json`) — 서버 전용. 클라이언트에는 `meta`, `intro`만 공개

| 필드 | 설명 |
|---|---|
| `meta` | `title`, `summary`(선택 화면용, 스포일러 금지), `difficulty`(1~5), `estMinutes`, `rounds`(조사→리포트→회의 반복 수) |
| `intro` | 게임 시작 때 전원에게 보여 줄 사건 개요 |
| `victim` | `name`, `description`, `foundAtPointId`(맵의 조사 포인트) |
| `suspects[]` | 용의자 NPC. `npcId`, `name`, `description`(공개 프로필), `roomId`(조사 중 머무는 방), `alibi`, `lies[]`, `secrets[]`, `answers` |
| `suspects[].answers` | `{jobId: 대사}`: 그 직업의 질문에 새로 줄 단서가 없을 때 하는 말. 정보가 되는 답은 대사가 아니라 NPC 출처 단서로 쓴다 |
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
| `MAP_LAYOUT_OVERLAP` | ERROR | 평면도에서 방이 겹침 |
| `MAP_ADJACENT_ROOMS_APART` | WARNING | 인접한 방인데 평면도에서 변이 맞닿지 않음 |
| `CASE_UNKNOWN_MAP` | ERROR | 없는 맵 참조 |
| `CASE_DUPLICATE_ID` | ERROR | clue/npc/선택지 id 중복 |
| `CASE_UNKNOWN_POINT` / `_NPC` / `_ROOM` / `_JOB` / `_CLUE` | ERROR | 없는 포인트/NPC/방/직업/단서 참조 |
| `CASE_JOB_CANNOT_INVESTIGATE_POINT` | ERROR | `revealedTo` 직업이 그 포인트를 조사할 수 없음 |
| `CASE_UNLOCK_CYCLE` | ERROR | `requires` 순환 |
| `CASE_FROM_ROUND_OUT_OF_RANGE` | ERROR | `fromRound` > `rounds` |
| `CASE_UNKNOWN_OPTION` | ERROR | 정답 동기/수법이 선택지에 없음 |
| `CASE_TOO_FEW_OPTIONS` | ERROR | 선택지 2개 미만 |
| `CASE_NPC_NO_ANSWER` | WARNING | 용의자에게 어떤 직업의 질문에 대한 답변이 없음(알리바이로 대신함) |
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

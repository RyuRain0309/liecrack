# 거짓의 틈 (liecrack)

용의자의 증언에서 모순을 잡아 진실을 파헤치는 AI 기반 추리 게임. 탐정 혼자 사건 현장(지금 샘플은 크루즈선)을 돌아다니며 조사하고, 동료 승무원에게 증거 감정을 맡기고, 용의자의 증언과 맞지 않는 증거를 내밀어
거짓말을 무너뜨린 뒤 범인을 입증하는 웹 추리 게임. 인물에게 문장으로 물으면 AI(Claude. 개발은 BAZE API Gateway 경유, 배포는 Claude Developer API 직접)가 그 인물을 연기한다.
기획은 [docs/SPEC.md](docs/SPEC.md) (10장 "확정 사항"이 우선).

**현재 단계: 3단계 완료** — 싱글 탐정 전환. 샘플 사건 두 개를 처음부터 범인 입증까지 플레이할 수 있다.
(1단계: 시나리오 스키마·검증기·샘플, 2단계: 멀티플레이형 텍스트 프로토타입 — 이후 싱글로 전환)

## 구조

```
backend/    Spring Boot 4 (Java 21, Gradle)
  src/main/java/kr/liecrack/
    scenario/model/        맵/사건 레코드, CaseIndex(id 색인, 증언의 화자 찾기)
    scenario/validation/   MapValidator, CaseValidator, CaseSolver(풀이 가능성), IssueCode
    scenario/              ScenarioReader(JSON+스키마), ScenarioCatalog, ScenarioRegistry(기동 시 로드)
    game/                  Game(규칙·상태), GamePhase(상태 머신), GameService(채팅 흐름: 대본 확정 → AI 말투), GameStore(메모리 보관·만료·상한)
    game/view/             GameView: 플레이어가 알아도 되는 것만 담은 화면 데이터
    ai/                    NpcVoice, PromptBuilder(인물 연기 프롬프트), ReplyFormat(응답 형식), ClaudeVoice(Claude API),
                           SpringAiVoice(Spring AI, OpenAI 호환), AiConfig
    web/                   REST API (/api/cases, /api/games, /api/health)
  src/main/resources/scenarios/
    schema/                map.schema.json, case.schema.json (JSON Schema 2020-12)
    maps/                  cruise_01.json
    cases/                 case_001.json, case_002.json
frontend/   React + TypeScript + Vite
  src/screens/             메인 화면(이어하기·사건 파일), 소개, 조사(도트 맵 + 대사창), 범인 지목(모두 모인 로비 장면), 결과
  src/world/               도트 맵: look.ts(방마다 가구 배치·인물 자리·스프라이트, 사건별 시신 그림, 도움말 조사 방법 그림), build.ts(타일 맵·충돌·경로),
                           assets.ts(쓰는 에셋 목록, scripts/gen-assets.py가 look.ts에서 생성)
  src/components/          WorldCanvas(Canvas 렌더러·이동·입력), PersonDialog(대화창), Notebook, CluePicker,
                           HowtoScene(맵 타일·인물 동작으로 그리는 조사 방법 그림), Face·Sprite(스프라이트 얼굴·전신)
  src/fonts/               도트 글꼴 갈무리(OFL, 한글·라틴만 남겨 줄인 파일, 만드는 법은 그 폴더 README)
assets/     구매 에셋(저장소에 없음, 아래 "에셋 준비")
docker-compose.yml
```

## 실행

### 에셋 준비
조사 화면의 그림은 bubbabba의 16×16 탑뷰 에셋(itch.io, 구매)을 쓴다. 라이선스상 재배포할 수 없어 **저장소에 넣지 않는다**(`.gitignore`의 `/assets/`).
저장소 루트에 `assets/<팩 폴더>/`로 풀어 둔다:
```
assets/Cruise_Ship/  Modern_Hotel/  Modern_Hospital/  Modern_Restaurant/  Modern_Casino/
       Factory_&_Warehouse/  Office_Building/  Roaring_Twenties/   (각 팩의 16×16 zip을 그대로 푼 것)
```
- 빌드에는 `frontend/src/world/assets.ts`에 적힌 파일만 들어간다(약 150개, 대부분 JS에 인라인). 폴더 전체를 공개하지 않는다.
- 에셋이 없으면 화면은 색 사각형으로 대신 그린다. 게임은 그대로 할 수 있다.
- 효과음은 Kenney [Interface Sounds](https://kenney.nl/assets/interface-sounds)(CC0, OpenGameArt 미러 `kenney_interfaceSounds.zip`)에서 쓰는 13개만 `assets/Kenney_Interface_Sounds/`에 둔다.
  수첩 소리는 CC0 원본 `assets/BookFlip_SFX/BookFlip2.wav`·`BookFlip12.wav`(OpenGameArt "Book Flip Sounds")와 `assets/Kenney_RPG_Audio/bookPlace1.ogg`(OpenGameArt `RPGsounds_Kenney.zip`)를 두고
  `frontend/scripts/make-sounds.sh`(ffmpeg 필요)로 `assets/Custom/sound/`에 만든다. 단서 기록 소리의 원본은 `assets/Pencil_Sounds/pencil_write.ogg`(OpenGameArt "Pencil Sounds", CC0).
  쓰는 파일과 상황은 `frontend/src/sound.ts`에 있다. 폴더가 없어도 빌드되고 소리만 나지 않는다.
- 에셋을 푼 뒤 한 번 `cd frontend && python3 scripts/compose-assets.py`(Pillow 필요)를 돌린다. 여러 에셋을 합친 소품
  (벤치+재떨이, 파라솔 탁자, 의자를 맞춘 테이블, 스툴 딸린 바, 휴게 세트, 칸막이 친 진찰대, 세로 회의 탁자 등)과,
  팩에 없는 방향의 소품(모니터 뒷면이 손님 쪽인 데스크, 방 안을 보는 대기 의자·서버 랙의 뒷면, 의자를 밀어 넣은 책상, 침대 발치 벤치, 객실 금고, 번호를 지운 구명정, 보안실 관제석 등)을 `assets/Custom/`에 만든다. 이것도 파생물이라 저장소에 없다.
- 방의 가구 배치·인물 자리·스프라이트는 `frontend/src/world/look.ts`에서 고친다. 고친 뒤 `cd frontend && python3 scripts/gen-assets.py`로
  `assets.ts` 목록을 다시 만든다(Vite는 `new URL(...)` 리터럴만 복사하므로 키마다 한 줄씩 적힌다).
- 배치를 점검할 때는 개발 서버에서 `http://localhost:5173/?overview`로 열면 배 전체가 한 화면에 그려진다(개발 빌드에서만).
  `?overview&hitbox`면 걸을 때 부딪히는 모양이 빨갛게 겹쳐 그려진다(투명 벽·숨는 자리 점검).
- 방·소품·화면을 바꿀 때는 [docs/DESIGN_NOTES.md](docs/DESIGN_NOTES.md)(디자인 참고사항: 플레이하며 나온 배치·소품·벽·안내 의견과 새 방 확인 순서)를 먼저 본다.
- 화면 글꼴은 구매 에셋이 아니다. 제목·버튼·이름표의 도트 글꼴 갈무리는 OFL이라 `frontend/src/fonts/`에 들어 있고, 본문은 시스템 한글 글꼴을 쓴다.

### Docker (전체)
```bash
docker compose up --build
# http://localhost:3000  → 메인 화면(이어하기·사건 파일)
# http://localhost:8080/api/health
```

**AI(직접 묻기, 대답에 인물 말투 입히기)를 쓰려면** 이 폴더(`liecrack/`)의 `.env` 파일에 키를 넣고 다시 띄운다(`.env`는 `.gitignore`에 들어 있다).
키가 없으면 문장으로 직접 묻기만 꺼지고, 추천 질문과 단서 첨부는 사건 대본 대사로 그대로 답한다.
```bash
echo 'BAZE_API_KEY=발급받은_키' > .env      # BAZE API Gateway (우선)
# 또는 echo 'ANTHROPIC_API_KEY=sk-ant-...' > .env   # Anthropic API 직접
docker compose up -d --build
```
- BAZE 키가 있으면 `https://factchat-cloud.mindlogic.ai/v1/gateway/claude`(Claude 호환 주소)로 보낸다. BAZE 키는 BAZE 왼쪽 아래 "API Gateway"에서 만든다.
- **배포(prod 프로필)**: `SPRING_PROFILES_ACTIVE=prod`면 `game.ai.endpoint=anthropic`이 되어 BAZE 키가 있어도 쓰지 않고 Claude Developer API(Anthropic)로만 보낸다(키는 `ANTHROPIC_API_KEY`). 개발 기본은 `endpoint=auto`(BAZE 우선).
- 모델과 제한은 `backend/src/main/resources/application.properties`의 `game.ai.*`에서 바꾼다
  (기본 `claude-haiku-5-5`, effort `low`, 게임당 200회, 질문 300자).
- 게이트웨이가 구조화 출력(`output_config.format`)을 거부하면 `game.ai.structured-output=false`로 끈다. 응답 속 JSON은 그대로 읽는다.
- **다른 회사 모델**을 쓰려면 `game.ai.provider=openai`로 바꾼다. BAZE의 OpenAI 호환 주소(`/v1/gateway`)를 Spring AI로 부르므로
  `game.ai.model`에 BAZE 모델 목록의 이름(예: `gpt-6-luna`)을 넣으면 된다. 환경 변수 `GAME_AI_PROVIDER`, `GAME_AI_MODEL`로도 바꿀 수 있다.

같은 질문 4개(알리바이, 추궁, 프롬프트 주입, 관계)로 비교한 결과(2026-11-24, BAZE 가격은 100만 토큰당 입력/출력):

| 모델 (경로) | 가격 | 응답 | 결과 |
|---|---|---|---|
| **claude-haiku-5-5** (anthropic, 기본) | $0.10 / $0.50 | 약 3초 | 자연스러움, 말한 증언 모두 기록, 주입 방어 |
| claude-haiku-5-5 (openai) | 〃 | 3~5초 | 위와 같음 |
| gpt-6-luna (openai) | $0.10 / $0.50 | 약 3초 | 자연스러움, 기록·방어 모두 정상 |
| gemini-3.5-flash-lite (openai) | $0.30 / $2.50 | 약 1.5초 | 빠르지만 추궁에 엉뚱한 증언을 그대로 읽음 |
| solar-mini4 (openai) | $0.10 / $0.40 | 1~3초 | 말한 증언을 빠뜨리고, 주입 질문에 증언을 한꺼번에 쏟아냄 |
| qwen3.8-flash (openai) | $0.15 / $0.47 | 10초 이상 | 너무 느림(시간 초과) |

### Docker (각각 단독)
```bash
docker build -t liecrack-backend backend && docker run -p 8080:8080 -e BAZE_API_KEY liecrack-backend
docker build -f frontend/Dockerfile -t liecrack-frontend . && docker run -p 3000:80 -e BACKEND_URL=http://host.docker.internal:8080 liecrack-frontend
```
프론트만 띄우면 페이지는 뜨고 `/api` 요청만 502가 난다.

### 로컬 개발
```bash
cd backend && ./gradlew bootRun          # :8080 (JDK 21 필요). 셸에 BAZE_API_KEY(또는 ANTHROPIC_API_KEY)가 있으면 자유 질문이 켜진다
cd frontend && npm install && npm run dev # :5173, /api 는 :8080 으로 프록시
```
8080이 이미 쓰이고 있으면(예: `docker compose`로 띄운 스택) 백엔드를 다른 포트로 띄우고 프록시 대상을 바꾼다:
```bash
java -jar backend/build/libs/app.jar --server.port=18080
cd frontend && API_TARGET=http://localhost:18080 npm run dev -- --port 5181
```

## 플레이 방법

1. 사건을 고르면 짧은 **브리핑**(무슨 일이 언제 어디서 일어났는지)만 나온다. 피해자·용의자·승무원은 미리 알려 주지 않는다.
   시신은 맵의 발견 장소에 실제로 있고(피는 그리지 않는다), 살펴보면 수첩 개요에 피해자 정보가 생긴다.
   처음 보는 사람은 이름표가 **???**이고, 말을 걸면 자기를 소개한다(용의자인지, 승무원의 감정 분야도 이때 알게 된다).
   **수첩**은 개요 / 인물(말을 나눈 사람) / 단서(물증·증언) 세 칸. 단서는 그림 카드다: 물증은 찾은 자리(맵의 그 소품), 증언·감정·자백은 말한 사람의 얼굴.
   채팅의 **단서 첨부**, 증언 말풍선의 모순 지적, 최후의 반론의 증거는 따로 뜨는 **단서 고르기 창**에서 고른다
   (왼쪽 그림 칸 목록, 오른쪽 고른 단서 자세히, 맞서는 증언·반론은 창 위에. 방향키로 고르고 Space/Enter로 첨부·지적·제시, Q/E는 물증·증언 거르기). 맵 화면의 **도움말**은 조사 → 다시 보기 → 대화 → 감정 → 모순 지적 → 범인 지목을
   한 쪽에 하나씩 큰 그림과 한두 문장으로 보여 주고 이전·다음(←/→)으로 넘긴다(처음 한 번은 저절로 뜬다). 화면에 보이는 키·버튼처럼 저절로 알 수 있는 것은 적지 않는다.
2. **조사 화면**은 배 전체를 위에서 내려다본 도트 맵이다. **방향키·WASD**로 걷고(8방향, 칸에 묶이지 않음, 벽에 비스듬히 대면 벽을 따라 미끄러짐, **Shift**를 누르고 있으면 달린다) **Space/Enter**로 바라보는 사람·물건을 조사한다.
   가구와는 그림에서 바닥에 닿은 부분으로 부딪혀 가까이 붙을 수 있고, 뒤에 서면 발끝만 살짝 가려진다. 파라솔 천·잎처럼 공중에 뜬 부분은
   막지 않고, 그 아래를 지나며 탐정을 크게 가리는 것은 반투명해진다. 위쪽 벽 앞에서는 바닥 첫 줄에 선다(머리가 벽을 한 칸만 덮는다).
   **클릭(탭)**하면 그곳까지 걸어가고, 사람·물건을 누르면 옆까지 가서 말을 건다. 대화는 맵 오른쪽 채팅 창, 조사 결과는 아래 대사창에 뜬다.
   카운터·책상 뒤에 선 사람(객실 매니저, 선상 의사, 바텐더)은 카운터 앞에서 그 사람과 똑바로 마주 서서 올려다보고 말을 건다(누르면 카운터 앞까지 간다).
   조금 비켜 서면 카운터 자체(진료 일지, 안내 데스크, 바)를 조사한다. 카운터 뒤 직원 자리에도 옆으로 걸어 들어가 직원 옆에 설 수 있다.
   조사 결과는 새 단서마다 한 장(발견 장면 + 그림 카드)씩이고, **Space/Enter**로 넘기다가 마지막 장에서 닫는다.
   머리 위 **?**는 처음 보는 곳·처음 보는 사람, 작은 점은 이미 조사한 곳. **어디를 다시 볼지는 알려 주지 않는다**:
   새로 알아낸 것과 이어지는 곳을 스스로 떠올려 다시 조사하면 그때 발견한다(막히면 승무원 조언). 바뀐 게 없으면 "이미 조사했다"고 나온다. **Tab**은 수첩(**Q/E**로 개요·인물·단서 칸 이동), **Esc**는 창 닫기.
   이동·조사·질문에는 제한이 없다.
   바라보거나 마우스를 올린 사람·물건은 이름표가 늘 그 위(머리 표시 위) 같은 자리에 뜬다.
   조작 키는 화면에 글로 늘어놓지 않고 쓰는 자리에 키 모양으로 보인다: 처음 걷기 전 탐정 머리 위 방향키,
   단추 옆 키(수첩 Tab, 닫기 Esc, 다음·닫기 Space, 이전 ←), 칸 양옆 Q/E.
3. **채팅으로 묻기:** 인물과의 대화는 채팅이 기본이다. 입력창 위 오른쪽에 **추천 질문**이 있다(용의자: 알리바이 / 피해자와의 관계 / 오늘 밤 본 것,
   승무원: 근무 중 본 것 / 승객들 이야기 / 조언 구하기). 이미 답을 얻은 주제(직접 물어서 얻었어도)는 추천 질문에서 빠진다. 추천 질문을 누르거나 **수첩 단서를 첨부**해 보내면 사건 데이터로 대답과 수첩 기록이 정해지고,
   AI가 연결돼 있으면 그 대사에 인물의 말투만 입힌다(AI가 단서를 더 꺼내지 않고, 실패하면 대본 대사 그대로). 문장만 보내면 AI가 인물을 연기한다.
   대화 중 털어놓은 내용은 수첩에 기록되고, 수첩에 있는 것만 증거가 된다. 조언은 무료로 다음에 볼 사람·장소만 짚어 준다.
4. **감정 의뢰:** 승무원에게 단서를 첨부해 보내면 분야에 맞을 때 분석 결과가 새 단서가 된다(시신 → 선상 의사, 통신 기록 → 통신 담당 등). 분야가 아니면 거절할 뿐 벌점은 없다.
5. **모순 지적:** 채팅의 용의자 증언 말풍선에서 "이 증언에 모순 지적"을 누르고 맞지 않는 증거 하나를 고른다. 맞으면 숨기던 것을 털어놓고(그 말도 다시 깰 수 있다),
   틀리면 **신뢰도**가 1 깎인다. 신뢰도 5칸을 모두 잃으면 실패.
6. **범인 지목과 최후의 반론:** "범인 지목"을 누르면 사건 이름과 용의자 얼굴 줄이 뜨는 전환 화면(2초쯤, 클릭·Space로 넘김) 뒤
   **용의자와 승무원 모두가 중앙 로비에 모인다**(용의자는 가운데 줄,
   승무원은 뒤 줄, 객실 매니저는 안내 데스크 뒤). 로비 안에서 걸어 다니다 범인 앞에서 Space(또는 클릭)로 지목하고 한 번 더 확인한다.
   **누구를 지목해도** 탐정이 그 자리에서 그 사람을 바라보며 지목하고(머리 위 !, 화면이 짧게 흔들림) 지목당한 사람이 반론한다. 맞혔는지는 알려 주지 않는다.
   반론과 대답은 화면 아래 대사창에 한 마디씩(Space로 넘김) 나오고, 지목한 사람과 탐정만 비추며 반론을 깨면 모인 사람들 머리 위에 !.
   지금 반론 아래 입력줄에서 **단서를 첨부하고 할 말을 써 보내면** 그 단서로 판정한다(틀리면 신뢰도 -1). AI가 있으면 지목당한 사람이
   그 말과 단서에 맞춰 받아치고, 단서 없이 말만 하면 판정 없이 받아치기만 한다. 범인은 기회·수단·동기에 대해 차례로 반론하고,
   **범인이 아니면 어떤 증거로도 깨지지 않는다.** 내밀 증거가 없거나 지목이 틀린 것 같으면 위쪽의 "물러나기"로 신뢰도 1을 내고 **물러나** 더 조사할 수 있고, "범인 지목"을 다시 누르면
   처음과 똑같이 모여 누구를 지목할지 다시 고른다(범인을 다시 지목하면 깬 반론 다음부터). 마지막 반론까지 깨면 로비에서 자백을
   들은 뒤 결과로 간다. 신뢰도를 다 잃으면 로비에서 "신뢰를 모두 잃었다" 뒤 실패 화면으로 간다(지목이 틀렸는지는 말하지 않는다).
   아래 창(조사 결과, 로비 대사창)은 늘 같은 크기이고 넘기는 단추는 늘 오른쪽 아래에 있다.
7. **결과:** 해결하면 진상, 최후의 반론과 깰 수 있었던 증거, 짚지 못한 거짓말, 실제 타임라인(재도전했으면 그 횟수).
   신뢰도를 다 잃으면(조사 중이든 대결 중이든) 진상 대신 **"신뢰를 잃었다"** 화면: **재도전**하면 모은 단서·깬 모순·대화는 그대로 두고
   신뢰도를 다시 채워 조사부터 한다(최후의 반론은 처음부터). **진상 보기**를 고르면 결과 화면이 나오고 그 판은 끝난다.

처음 열거나 새로고침하면 하던 화면으로 바로 가지 않고 **메인 화면**부터 뜬다. 이 브라우저에서 하던 게임이 서버에 남아 있으면
맨 위 **이어하기**로 그 화면(과 탐정이 서 있던 자리)에 돌아간다. 게임 중에도 상단의 **메인 화면**으로 나갔다가 이어할 수 있다.
하던 게임이 있을 때 다른 사건을 맡으면 한 번 더 묻는다(새로 맡으면 하던 게임은 이어할 수 없다).
게임은 서버 메모리에만 있으므로 서버를 재시작하면 사라진다. 마지막 활동 뒤 2시간이 지난 게임도 지운다(2,000개가 차면 가장 오래 쉰 게임부터).

서버 한도(`application.properties`): 같은 IP는 새 게임을 1분에 5개까지(`game.create-per-minute`, 넘으면 `429 RATE_LIMITED`). AI 호출은 서버 전체에서 하루 2,000회까지(`game.ai.daily-limit`, 한국 시간 자정에 초기화). 다 쓰면 자유 질문이 꺼지고 나머지는 대본 대사로 진행한다.

## API

응답은 그 시점의 화면 데이터(`GameView`). 규칙 위반은 `400 {code, message}`(코드는 `RuleViolation`).

| 메서드 | 경로 | 본문 |
|---|---|---|
| GET | `/api/cases` | 사건 목록(meta만) |
| POST | `/api/games` | `{caseId}` → 새 게임 |
| GET | `/api/games/{id}` | |
| POST | `/api/games/{id}/start` | |
| POST | `/api/games/{id}/move` | `{roomId}` |
| POST | `/api/games/{id}/investigate` | `{pointId}` |
| POST | `/api/games/{id}/talk` | `{npcId, message?, suggestion?, clueId?}` — 대화(채팅). `suggestion`은 추천 질문 id(용의자 `ALIBI`/`VICTIM`/`NIGHT`, 승무원 `DUTY`/`PASSENGERS`/`ADVICE`, 맞지 않으면 `WRONG_TOPIC`), `clueId`는 수첩 단서 첨부(용의자: 보여 주며 묻기, 승무원: 감정 의뢰 + 그 단서에 대한 증언). 이 둘은 사건 데이터로 답이 정해지고 AI는 말투만 입힌다(실패·키 없음·횟수 소진이면 대본 대사). 문장만 보내면 AI 자유 질문(키가 없으면 `AI_UNAVAILABLE`, AI 오류는 `AI_ERROR`). 말투 입히기도 AI 횟수(게임당 200)에 들어간다 |
| POST | `/api/games/{id}/point-out` | `{npcId, evidenceId, message?}` — 채팅의 [모순 지적]. 그 용의자의 깨지지 않은 증언 중 이 증거로 깨지는 것을 서버가 찾는다. 없으면 신뢰도 -1(같은 사람에게 같은 증거 다시 못 냄), 받아치는 말은 AI가 증거를 짚어 말투를 입힌다 |
| POST | `/api/games/{id}/contradict` | `{statementId, evidenceId}` — 증언을 골라 지적(풀이기·테스트용). 틀리면 신뢰도 -1 |
| POST | `/api/games/{id}/accusation/begin` | 범인 지목 화면으로(모두를 모은 로비를 그리도록 지목·대결 중에도 `plan`을 보낸다). 물러났다 다시 와도 누구를 지목할지 처음부터 고른다(`accusation.lines`에 앞선 대결의 말) |
| POST | `/api/games/{id}/accusation/cancel` | 조사로 돌아가기 |
| POST | `/api/games/{id}/accuse` | `{culpritNpcId}` — 누구를 지목해도 최후의 반론(CONFRONT). 범인이 아니면 그 반론은 어떤 증거로도 깨지지 않고, 화면 데이터는 범인과 맞설 때와 같은 모양이다 |
| POST | `/api/games/{id}/rebut` | `{evidenceId, message?}` — 지금 반론에 증거 내밀기. 판정은 증거로만 하고 `message`(탐정이 쓴 말)는 대사로 남는다. 틀리면 신뢰도 -1(범인이 아닌 사람과 맞서다 0이 되면 `WRONG_CULPRIT`). AI가 있으면 지목당한 사람이 받아친 말에 그 말과 증거에 맞춘 말투를 입힌다(실패·키 없음·횟수 소진이면 대본 대사) |
| POST | `/api/games/{id}/accusation/talk` | `{message}` — 대결 중 증거 없이 말하기. AI가 지목당한 사람을 연기해 받아친다(판정·신뢰도 변화 없음, 털어놓을 말 없음). 키가 없으면 `AI_UNAVAILABLE`, AI 오류는 `AI_ERROR`, AI 횟수(게임당 200)에 들어간다 |
| POST | `/api/games/{id}/retry` | 실패한 판을 조사로 돌아가 다시(모은 단서·깬 모순·대화는 그대로, 신뢰도는 다시 채우고 최후의 반론은 처음부터). 실패한 판은 진상 보기를 고르기 전까지 `failed`가 참이고 `reveal`을 보내지 않는다 |
| POST | `/api/games/{id}/give-up` | 실패한 판의 진상 보기(`reveal`을 보낸다). 그 뒤로는 다시 할 수 없다 |
| POST | `/api/games/{id}/accusation/retreat` | 최후의 반론에서 물러나 조사로(신뢰도 -1, 0이면 실패). 다시 지목할 때까지 화면 데이터의 `confrontPaused`가 참 |

## 테스트

```bash
cd backend && ./gradlew test
```

| 테스트 | 내용 |
|---|---|
| `SamplePlaythroughTest` | 샘플 두 사건을 엔진의 공개 행동만으로 끝까지 푼다(모든 곳 조사, 모두에게 모든 질문, 모든 감정, 정답 모순만 지적, 최후의 반론까지). 신뢰도를 잃지 않고 해결, 모든 단서·모순에 닿음 |
| `PlaythroughLeakTest` | 위 풀이 중 **매 행동 뒤** 화면 데이터 유출 검사(`LeakCheck`: 진상·입증 정답, 얻지 않은 단서의 id·본문, 깨지 않은 모순의 반응, 인물 말투 설정, 하지 않은 반박 대사, 아직 안 들은 반론, 지목하지 않은 사람의 반론). 범인이 아닌 사람을 먼저 지목했다 물러나는 풀이도 |
| `GameTest` | 이동(따로 남기지 않음), 조사·연계 단서와 조사 결과(가장 최근 것만 번호와 함께), 주제/단서 질문(용의자·승무원 주제 구분), 조언(단계별 힌트, 정답 미노출), 감정(분야 밖 거절), 모순 정답/헛짚음/중복 거절, 신뢰도 0 실패, 최후의 반론(누구를 지목해도 대결, 범인이 아니면 어떤 증거로도 안 깨짐·신뢰도를 다 잃으면 오지목 실패, 틀린 증거 -1·중복 거절, 끝까지 깨면 해결, 취소 불가, 물러나기 -1·다시 고르기·범인은 남은 반론부터·마지막 칸이면 실패, 증거와 함께 쓴 말은 대사로만·증거 없이 한 말은 판정 없이), 실패 뒤 재도전(단서는 그대로·신뢰도 다시·반론은 처음부터)과 진상 보기(그 뒤 재도전 불가) |
| `GameChatTest`, `GameServiceChatTest` | 자유 질문: 후보 밖 id 무시, 길이·횟수 제한, AI 실패 시 횟수 차감 없음, 키 없을 때 거절. 채팅: 대본으로 단서를 먼저 정하고 AI는 말투만(AI가 다른 id를 말해도 무시), 실패·키 없음·횟수 소진이면 대본 대사(가짜 AI 사용). 대결: 판정은 내민 증거로, AI는 받아친 말에만 말투(실패·키 없음이면 대본), 증거 없이 한 말은 판정 없이 AI가 받아침(키 없음·실패·횟수 소진 처리) |
| `GameTalkTest` | 채팅의 대본 차례: 추천 질문 = 주제 질문, 조언, 없는 질문 거절, 단서 첨부(승무원 감정·증언·분야 밖 거절, 용의자 보여 주기), 말투 재료(이번에 할 말·이미 한 말만), 말투 바꾸기, 그사이 대화가 바뀌면 그대로, 횟수 소진 |
| `PromptBuilderTest` | **프롬프트 유출 검사**: 범인의 프롬프트에 진상·타임라인·잠긴 자백·다른 인물 단서가 없음, 털어놓을 후보 = 버튼 질문으로 얻을 수 있는 것, 메시지 교대 규칙. 지목당한 사람의 프롬프트에는 지금 반론·이미 한 말·내민 증거만 있고 범인인지·다른 반론·자백은 없음, **범인이든 아니든 역할과 규칙이 같음** |
| `ClaudeVoiceTest`, `AiConfigTest` | 응답 형식(말할 항목 → 대사 → 실제로 말한 항목 순서), 두 목록을 합친 기록, 응답 해석(코드 펜스·앞뒤 글 허용), 키와 연결 방식에 따른 연결처 선택(개발은 BAZE 우선, 배포는 Anthropic만). 실제 API는 부르지 않음 |
| `GameViewMapperTest` | 답을 얻은 주제(직접 물어서 얻었어도)·얻을 것 없이 물어본 주제는 추천 질문에서 빠짐, 실패한 판은 진상 보기 전까지 진상·지목 결과를 보내지 않음, 재도전 횟수, 평면도(맵 생성 재료, 지목·대결 중에도), 수첩(출처·증언 여부·깨짐·헛짚은 증거), 인물, 추궁·결과 화면(대결 도중 끝나면 마지막 말과 자백까지 대결 기록, 다시 고를 때 앞선 대결의 말), **범인이 아닌 사람과 맞설 때도 대결 화면 모양이 같음** |
| `GameControllerTest` | REST API, 오류 코드, 사건 목록에 비공개 정보가 없는지 |
| `SampleScenariosTest` | 샘플 맵/사건이 오류·경고 없이 통과, 모든 단서와 모순에 닿을 수 있음, **결정적 증거가 늦게 열림**(기회·동기 반론 증거 3단계 이상) |
| `CaseSolverTest` | 풀이 가능성 계산(감정으로만 열리는 단서, 모순을 깨야 나오는 자백, 증거는 하나만 있어도 됨, 순환) |
| `ScenarioReaderTest` | JSON 문법/스키마 위반 검출, 샘플 파일의 스키마 준수, 출처 종류별 필드 |
| `MapValidatorTest`, `CaseValidatorTest` | 규칙마다 하나씩 깨뜨려 코드 확인 (`fixtures/tiny` 최소 맵·사건 기반) |
| `ScenarioRegistryTest` | 폴더 로드, 오류 시 기동 실패, 파일 간 id 중복 |
| `HealthControllerTest` | Spring 컨텍스트 기동 + health 응답 |

시나리오에 ERROR가 하나라도 있으면 **서버가 기동하지 않는다.** 잘못된 파일로 띄워 보려면:
```bash
cd backend && ./gradlew bootJar
java -jar build/libs/app.jar --scenarios.location=file:src/test/resources/fixtures/broken
# → IllegalStateException: 시나리오 검증 실패 ... [ERROR] CASE_UNKNOWN_POINT @ clues[k_trace].source.pointId ...
```

---

## 시나리오 작성 가이드

**이야기 설계(3막 구조, 거짓말의 이유, 결정적 증거 늦추기, 최후의 반론 쓰는 법)는 [docs/STORY_GUIDE.md](docs/STORY_GUIDE.md)를 먼저 본다.**
여기서는 파일 형식만 다룬다.

시나리오 = **맵**(무대, 재사용) + **사건**(이야기, 맵을 참조). 파일을 `scenarios/maps/`, `scenarios/cases/`에 넣으면 기동 시 자동으로 읽고 검증한다.
각 파일 첫 줄의 `"$schema": "../schema/....schema.json"`을 두면 VS Code 등에서 자동완성과 오류 표시가 된다.
id는 모두 영문 소문자 snake_case (`^[a-z][a-z0-9_]*$`), 텍스트는 한국어.

### 맵 (`maps/*.json`)

| 필드 | 설명 |
|---|---|
| `mapId`, `name`, `description` | |
| `startRoomId` | 탐정이 시작하는 방 |
| `detective` | `{name, description}`: 플레이어가 맡는 탐정 |
| `investigators[]` | 동료 승무원 `{npcId, name, role, description, roomId, persona, specialty, deflect}`. `persona`는 말투·성격(AI 연기용, 사건 정보 금지), `specialty`는 감정 분야(화면에 보임), `deflect`는 할 말이 없을 때 짧게 모른다고 하는 대사("기록에 없는 일은 말씀드리기 어렵습니다" 같은 핑계 말고) |
| `rooms[].adjacent` | 바로 이어진 방. **양방향으로 적는다.** 화면의 맵에서 방 사이 문을 놓고, 모든 방에 갈 수 있는지 검증하는 데 쓴다 |
| `rooms[].layout` | `{x, y, w, h}`: 평면도 격자 위 위치와 크기(칸). 겹치면 안 되고, 인접한 방은 변이 맞닿게 둔다 |
| `rooms[].investigationPoints[]` | `{pointId, name, description}`. `description`은 단서가 없을 때 보여 줄 묘사. `pointId`는 맵 전체에서 유일 |

### 사건 (`cases/*.json`) — 서버 전용

| 필드 | 설명 |
|---|---|
| `meta` | `title`, `summary`(선택 화면용, 스포일러 금지), `difficulty`(1~5), `estMinutes` |
| `intro` | 소개 화면의 사건 개요. AI 프롬프트의 상황 설명으로도 쓴다 |
| `victim` | `name`, `description`, `foundAtPointId`(맵의 조사 지점) |
| `suspects[]` | `{npcId, name, description, roomId, persona, deflect, retort}`. `persona`에 범인 여부나 숨기는 사실을 쓰지 않는다. `retort`는 엉뚱한 증거로 몰아붙였을 때 받아치는 대사 |
| `clues[]` | 아래 참고 |
| `replies[]` | 선택. `{npcId, topic, text}`: 기본 질문에 단서 없이 하는 대답(수첩에 남지 않음). 그 인물·주제에 단서 대답(`TALK`+`topic`)이 없을 때 회피 대사 대신 쓴다. 본 게 없으면 없다고 그 인물 말투로 쓴다("별일 없었습니다. 밤새 경보 한 번 울리지 않았고…"). 인물마다 물을 수 있는 주제에는 단서 대답이나 `replies`가 하나 있어야 한다 |
| `contradictions[]` | `{contradictionId, statementId, evidence[], reaction, clears?}`: 용의자 증언과 그것을 깨는 증거(하나라도 내밀면 깨짐), 깨졌을 때 반응 대사. `clears: true`면 깨는 순간 그 용의자의 혐의가 풀린다(함정 용의자용) |
| `truth` | `culpritNpcId`, `timeline[]`(`time` HH:MM, `npcId`/`roomId` 선택, `event`), `rebuttals[]`(최후의 반론: `label`, `claim`, `evidence[]`, `reply`), `defenses[]`(범인이 아닌 용의자가 지목당했을 때의 반론 `{npcId, claim}`, 사람마다 하나, 깨지지 않는다), `confession`(마지막 자백), `explanation` |

**단서 (`clues[]`)**

| 필드 | 설명 |
|---|---|
| `kind` | `EVIDENCE`(물증) 또는 `TESTIMONY`(증언). 모순을 지적할 수 있는 것은 용의자의 증언뿐 |
| `title` | 증거 목록에 보일 짧은 이름. 증언은 `인물: 요지` 꼴로 쓴다. 예: `정태오: 22시 이후 갑판 벤치에 있었다` |
| `text` | 본문. 증언은 따옴표 없이 인물의 말만 쓴다 |
| `source` | 얻는 방법(아래) |
| `requires` | 선택. 이 단서들을 모두 수첩에 가지고 있어야 얻을 수 있다 |
| `before` | 선택, 조사 지점 단서만. 아직 얻을 수 없을 때 그곳을 조사하면 보이는 모호한 문장(예: "장갑 몇 켤레가 걸려 있다. 특별해 보이지는 않는다.") |
| `found` | 선택, 조사 지점 단서만. 정보를 얻고 다시 조사해 발견할 때 본문 앞에 붙는 장면(왜 이제야 보이는지) |

| `source.type` | 필드 | 얻는 때 |
|---|---|---|
| `POINT` | `pointId` | 그 지점을 조사할 때 |
| `TALK` | `npcId` + `topic` | 그 인물에게 그 주제를 물을 때. 용의자 `ALIBI`/`VICTIM`/`NIGHT`, 승무원 `DUTY`(근무 중 본 것)/`PASSENGERS`(승객들 이야기) |
| `TALK` | `npcId` + `about`(단서 id) | 그 단서를 보여 주며 물을 때 |
| `ANALYSIS` | `npcId`(승무원) + `input`(단서 id) | 그 단서를 감정 의뢰할 때 |
| `BREAK` | `contradictionId` | 그 모순을 깰 때 바로(`requires`를 둘 수 없음). 화자는 깨진 증언의 주인 |

**작성 요령.** 기본 주제(알리바이/관계/오늘 밤)에는 그 질문에 맞는 말만 쓴다. 금고·보험처럼 숨기는 화제는
관련 단서를 보여 주며 물을 때(`about`) 나오게 하고, 그 거짓을 깨는 증거는 질문에 쓴 단서가 아닌 다른 단서로 둔다
(case_001: 열린 금고를 보여 주면 윤서진이 "손댄 적 없다" → 객실 매니저가 본 봉투로 반박).
거짓 증언마다 모순을 하나 두고, 그 증언을 깨는 증거를 둘 이상 준비하면 막힐 일이 줄어든다.
자백도 증언이므로 다시 모순을 걸어 "겹겹이 자백"을 만들 수 있다(case_001의 정태오: 벤치 → 로비 → 서류만 전했다 → 함께 술잔을 들었다).
레드헤링 인물에게도 거짓말과 모순을 주고, 깨면 무고가 드러나게 한다(`clears: true`, case_001의 비서 현금, 조카의 전화).
자백이 막다른 길이 되지 않게, 자백마다 다음으로 이어지는 것을 둔다: 자백을 `requires`로 여는 조사 지점, 다른 거짓말을 깨는 증거가 되는 새 증언 등.

```
case_002 예시
조사  기관실 계단 → 감정사의 시신 ─(선상 의사 감정)→ 사인: 뒤에서 밀려 추락
조사  선내 전화 교환기(사인 필요) → 기관실 → 감정사 객실 통화 22:52
질문  류지환에게 통화 기록을 보여 주며 묻기 → "아무한테도 전화한 적 없다"
모순  "전화한 적 없다" ← 통신 담당 "기관실 내선은 당직자만" / 근무표 → "보안팀 부탁으로 전화했다"
모순  "보안팀 부탁" ← 보안팀장 "금고 경보 없었다" → "보안팀을 사칭해 불러냈다"
입증  기회: 근무표 / 수단: 장갑 기름 감정 / 동기: 위성 메시지(통신 담당 감정)
```

### 검증 규칙

ERROR가 있으면 기동 실패, WARNING은 로그만 남긴다. 코드는 `IssueCode` enum과 같다.

| 코드 | 수준 | 의미 |
|---|---|---|
| `PARSE_ERROR` | ERROR | JSON 문법 오류 |
| `SCHEMA_VIOLATION` | ERROR | 스키마 위반(필수 필드, 타입, id 형식, 알 수 없는 필드, 출처 필드 조합, 빈 입증 칸 등) |
| `CATALOG_DUPLICATE_ID` | ERROR | 여러 파일에 같은 `mapId`/`caseId` |
| `MAP_DUPLICATE_ID` | ERROR | room/point/승무원 id 중복 |
| `MAP_UNKNOWN_START_ROOM` | ERROR | 시작 방이 없음 |
| `MAP_UNKNOWN_ADJACENT_ROOM` | ERROR | 없는 방과 인접 |
| `MAP_SELF_ADJACENT` | ERROR | 자기 자신과 인접 |
| `MAP_ADJACENCY_NOT_SYMMETRIC` | ERROR | A→B만 있고 B→A가 없음 |
| `MAP_ROOM_UNREACHABLE` | ERROR | 시작 방에서 갈 수 없는 방 |
| `MAP_UNKNOWN_ROOM` | ERROR | 승무원이 없는 방에 있음 |
| `MAP_LAYOUT_OVERLAP` | ERROR | 평면도에서 방이 겹침 |
| `MAP_ADJACENT_ROOMS_APART` | WARNING | 인접한 방인데 평면도에서 변이 맞닿지 않음 |
| `CASE_UNKNOWN_MAP` | ERROR | 없는 맵 참조 |
| `CASE_DUPLICATE_ID` | ERROR | clue/npc/contradiction id 중복, 용의자 id가 승무원 id와 겹침 |
| `CASE_UNKNOWN_POINT` / `_NPC` / `_ROOM` / `_CLUE` / `_CONTRADICTION` | ERROR | 없는 지점/인물/방/단서/모순 참조(범인과 `defenses`의 인물은 용의자여야 함) |
| `CASE_ANALYST_NOT_INVESTIGATOR` | ERROR | 감정 담당이 승무원이 아님 |
| `CASE_TOPIC_NOT_FOR_NPC` | ERROR | 그 인물에게 물을 수 없는 주제(용의자에게 `DUTY`, 승무원에게 `ALIBI` 등) |
| `CASE_BREAK_CLUE_REQUIRES` | ERROR | BREAK 단서에 `requires`가 있음 |
| `CASE_CONTRADICTION_NOT_SUSPECT_TESTIMONY` | ERROR | 모순 대상이 용의자의 증언이 아님 |
| `CASE_CONTRADICTION_SELF_EVIDENCE` | ERROR | 모순의 증거에 대상 증언 자신이 있음 |
| `CASE_CONTRADICTION_DUPLICATE_TARGET` | ERROR | 같은 증언에 모순이 둘 이상 |
| `CASE_CULPRIT_CLEARED` | ERROR | 범인의 모순에 `clears`가 붙어 있음 |
| `CASE_DEFENSE_MISMATCH` | ERROR | 범인이 아닌 용의자마다 `truth.defenses`가 하나씩 있지 않음(빠짐, 중복, 범인의 것) |
| `CASE_UNLOCK_CYCLE` | ERROR | requires/about/input/증언 의존이 순환 |
| `CASE_CLUE_UNREACHABLE` | ERROR | 어떤 순서로도 얻을 수 없는 단서 |
| `CASE_CONTRADICTION_UNREACHABLE` | ERROR | 증언이나 증거를 얻을 수 없어 깰 수 없는 모순 |
| `CASE_REBUTTAL_UNREACHABLE` | ERROR | 최후의 반론을 깰 단서를 하나도 얻을 수 없음 |
| `CASE_CULPRIT_UNBREAKABLE` | WARNING | 범인의 증언 중 깰 수 있는 모순이 없음 |
| `CASE_NPC_SILENT` | WARNING | 인물에게서 얻을 단서(대화/감정)가 하나도 없음 |
| `CASE_POINT_TEXT_UNUSED` | WARNING | 보일 일이 없는 `before`/`found`(조사 지점 단서가 아니거나, `requires` 없이 `before`만 있음) |
| `CASE_TOPIC_UNANSWERED` | WARNING | 기본 질문에 대답(그 주제의 단서나 `replies`)이 없어 회피 대사로 넘어감 |
| `CASE_REPLY_UNUSED` | WARNING | 쓰일 일이 없는 `replies`(같은 인물·주제에 단서 대답이 있거나 대답이 둘 이상) |

구조 검사(필수 필드·타입·형식)는 JSON Schema가, 참조·게임 규칙 검사는 Java 검증기가 맡는다. 스키마를 통과하지 못한 파일은 Java 검증을 건너뛴다.

## 라이선스

이 저장소의 코드와 사건 데이터는 [MIT](LICENSE).
- 조사 화면의 그림 에셋(bubbabba, itch.io 구매)은 저장소에 없고 MIT 대상이 아니다. 재배포할 수 없다.
- 효과음 원본(Kenney, OpenGameArt)은 CC0이고, 저장소에는 없다.
- 도트 글꼴 갈무리(`frontend/src/fonts/`)는 [SIL OFL 1.1](frontend/src/fonts/OFL.md)을 따른다.

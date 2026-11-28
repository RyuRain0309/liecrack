// 백엔드 GameView / CaseSummary 와 같은 모양 (backend/.../game/view/GameView.java)

export type Phase = 'CASE_INTRO' | 'INVESTIGATE' | 'ACCUSE' | 'CONFRONT' | 'REVEAL'
export type ClueKind = 'EVIDENCE' | 'TESTIMONY'
/** 단서를 얻은 방법: 조사 지점, 대화, 감정, 모순을 깨서 털어놓음 */
export type SourceType = 'POINT' | 'TALK' | 'ANALYSIS' | 'BREAK'
export type Mark = 'NONE' | 'BROKEN' | 'MISS'
export type Ending = 'SOLVED' | 'WRONG_CULPRIT' | 'CREDIBILITY_LOST'

export interface CaseSummary {
  caseId: string
  title: string
  summary: string
  difficulty: number
  estMinutes: number
  mapName: string
}

export interface GameView {
  gameId: string
  phase: Phase
  caseInfo: CaseInfo
  credibility: number
  maxCredibility: number
  aiEnabled: boolean
  plan: PlanView | null
  notebook: Note[]
  people: Person[]
  /** 가장 최근에 조사 지점을 살핀 결과(조사 결과 창). 조사한 적이 없으면 null */
  finding: Finding | null
  accusation: AccusationView | null
  /** 최후의 반론에서 물러난 뒤 아직 다시 지목하지 않았다(다시 지목하면 누구를 지목할지 처음부터 고른다) */
  confrontPaused: boolean
  /** 실패로 끝났고 아직 진상을 보지 않았다(실패 화면: 재도전·진상 보기). 이때는 reveal이 없다 */
  failed: boolean
  reveal: RevealView | null
}

export interface CaseInfo {
  title: string
  intro: string
  mapName: string
  detectiveName: string
  detectiveDescription: string
  victimName: string
  victimDescription: string
  victimFoundAt: string
  /** 시신이 있는 조사 지점(맵에 시신을 그리고, 살펴본 뒤 수첩 개요에 피해자 정보를 보여 준다) */
  victimPointId: string
  startRoomName: string
}

export interface PlanView {
  cols: number
  rows: number
  currentRoomId: string
  rooms: PlanRoom[]
}

export interface PlanRoom {
  roomId: string
  name: string
  description: string
  x: number
  y: number
  w: number
  h: number
  /** 문으로 이어진 방 */
  adjacent: string[]
  points: PlanPoint[]
  people: string[]
}

export interface PlanPoint {
  pointId: string
  name: string
  description: string
  /** 한 번이라도 조사했는지(다시 볼 것이 생겼는지는 알려 주지 않는다) */
  visited: boolean
}

export interface Note {
  clueId: string
  kind: ClueKind
  title: string
  text: string
  source: string
  sourceType: SourceType
  /** 조사 지점에서 얻었으면 그 지점(단서 그림은 그 자리) */
  pointId: string | null
  /** 대화·감정·자백이면 그 말을 한 사람(단서 그림은 그 얼굴) */
  npcId: string | null
  speakerNpcId: string | null
  /** 모순을 지적할 수 있는 용의자 증언 */
  statement: boolean
  broken: boolean
  /** 이 증언에 내밀었다가 헛짚은 증거 id */
  missed: string[]
  /** 감정 결과면 감정을 맡긴 단서 id. 수첩은 그 단서 아래에 붙인다 */
  about: string | null
  /** 모순을 짚어 새로 털어놓은 말이면 고쳐진 원래 증언 id. 수첩은 원래 증언에 줄을 긋고 그 아래 답글처럼 붙인다 */
  corrects: string | null
}

export interface Person {
  npcId: string
  name: string
  title: string
  description: string
  roomId: string
  roomName: string
  suspect: boolean
  specialty: string | null
  /** 함정 용의자의 거짓말을 깨서 혐의가 풀렸는지 */
  cleared: boolean
  /** 말을 나눈 적이 있는지. 처음 보는 사람이면 이름·프로필을 숨기고, 말을 걸 때 자기소개(INTRO)를 청한다 */
  met: boolean
  /** 채팅 입력창 위의 추천 질문. 처음 보는 사람이면 맨 앞에 INTRO, 용의자: ALIBI/VICTIM/NIGHT, 승무원: DUTY/PASSENGERS/ADVICE */
  suggestions: Suggestion[]
  lines: Line[]
  /** [모순 지적]으로 이 사람에게 내밀었다가 헛짚은 증거(다시 내밀 수 없다) */
  missed: string[]
}

export interface Suggestion {
  id: string
  /** 탐정이 하는 말(칩에 그대로 보인다). 이미 답을 얻은 주제는 서버가 빼고 보낸다 */
  question: string
}

export interface Line {
  detective: boolean
  text: string
  revealed: string[]
  mark: Mark
}

/** 조사 지점을 살핀 결과. seq는 몇 번째로 살핀 것인지(화면이 새 결과인지 가린다) */
export interface Finding {
  seq: number
  pointId: string
  /** "이름 조사:" 머리 뒤에 단서마다 발견 장면과 "· 본문", 끝에 아직 얻을 수 없는 단서의 실마리 */
  text: string
  /** 이번에 새로 얻은 단서 */
  clueIds: string[]
}

export interface AccusationView {
  suspects: { id: string; name: string; cleared: boolean }[]
  /** 지금까지 대결에서 오간 말(물러났다가 다시 왔으면 앞선 대결의 말도) */
  lines: ConfrontLine[]
  /** 지금 맞서는 대결. 지목하기 전에는 null */
  confront: ConfrontView | null
}

export interface ConfrontLine {
  /** 말한 인물(탐정이면 null) */
  npcId: string | null
  text: string
  mark: Mark
  /** 지목당한 사람이 내세운 반론(지금 반론이면 대사창의 반론 칸에 따로 보인다) */
  claim: boolean
}

/** 범인이 아닌 사람과 맞설 때도 범인의 첫 반론과 같은 번호·이름표·반론 수로 온다(맞혔는지 드러내지 않는다) */
export interface ConfrontView {
  accusedId: string
  accusedName: string
  label: string
  /** 지금 반론 번호(1부터) */
  number: number
  total: number
  /** 지목당한 사람의 지금 반론 */
  claim: string
  /** 지금 반론에 내밀었다가 헛짚은 증거 id */
  missed: string[]
}

export interface RevealView {
  ending: Ending
  solved: boolean
  /** 실패한 뒤 조사로 돌아가 다시 한 횟수 */
  retries: number
  culpritId: string
  culpritName: string
  /** 지목한 사람(지목하지 못하고 끝났으면 null) */
  accusedId: string | null
  accusedName: string | null
  /** 해결했을 때 범인의 자백 */
  confession: string | null
  explanation: string
  /** npcId: 그 일을 한 인물(피해자나 여럿이 한 일이면 null) */
  timeline: { time: string; npcId: string | null; roomName: string | null; event: string }[]
  rebuttals: { label: string; claim: string; titles: string[] }[]
  brokenCount: number
  contradictionCount: number
  missedLies: { speakerName: string; statementTitle: string; evidenceTitles: string[] }[]
}

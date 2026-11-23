// 백엔드 GameView / CaseSummary 와 같은 모양 (backend/.../game/view/GameView.java)

export type Phase = 'CASE_INTRO' | 'INVESTIGATE' | 'REPORT' | 'MEETING' | 'FINAL_VOTE' | 'REVEAL'
export type PointStatus = 'NOT_VISITED' | 'VISITED' | 'NEW_LEAD'
export type ChallengeState = 'NONE' | 'CONFIRMED' | 'EXPOSED'

export interface JobOption {
  jobId: string
  name: string
  description: string
}

export interface CaseSummary {
  caseId: string
  title: string
  summary: string
  difficulty: number
  estMinutes: number
  rounds: number
  mapName: string
  playerCount: number
  jobs: JobOption[]
}

export interface GameView {
  gameId: string
  phase: Phase
  round: number
  rounds: number
  apPerRound: number
  caseInfo: CaseInfo
  player: PlayerView
  plan: PlanView | null
  notebook: Note[]
  reports: ReportView[]
  reportCandidates: Note[]
  challengesLeft: number
  log: LogLine[]
  voteOptions: VoteOptions | null
  reveal: RevealView | null
}

export interface CaseInfo {
  caseId: string
  title: string
  intro: string
  victim: { name: string; description: string; foundAt: string }
  suspects: { npcId: string; name: string; description: string; roomName: string }[]
  jobs: { jobId: string; name: string; description: string; bot: boolean }[]
  startRoomName: string
}

export interface PlayerView {
  jobId: string
  jobName: string
  jobDescription: string
  ap: number
  /** 이 직업의 대화 버튼 문구 */
  interviewLabel: string
  /** 이 직업이 인물에게 묻는 말 */
  interviewQuestion: string | null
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
  points: PlanPoint[]
  npcs: PlanNpc[]
}

export interface PlanPoint {
  pointId: string
  name: string
  description: string
  status: PointStatus
}

export interface PlanNpc {
  npcId: string
  name: string
  status: PointStatus
}

/** 플레이어가 직접 찾은 단서 */
export interface Note {
  clueId: string
  text: string
  source: string
  round: number
  isPublic: boolean
}

export interface ReportView {
  round: number
  jobId: string
  jobName: string
  mine: boolean
  clues: ReportedClue[]
}

export interface ReportedClue {
  entryId: number
  clueId: string
  /** 공유된 내용. 거짓으로 밝혀졌으면 진실 */
  text: string
  source: string
  state: ChallengeState
  /** 거짓으로 밝혀진 경우 원래 보고됐던 내용 */
  retractedText: string | null
  challengeable: boolean
}

export interface LogLine {
  round: number
  text: string
  mine: boolean
}

export interface Option {
  id: string
  text: string
}

export interface VoteOptions {
  suspects: Option[]
  motives: Option[]
  methods: Option[]
  insiderCandidates: Option[]
}

export interface Verdict {
  chosen: string
  answer: string
  correct: boolean
}

export interface RevealView {
  investigatorsWin: boolean
  bonusCount: number
  maxBonus: number
  culprit: Verdict
  motive: Verdict
  method: Verdict
  insider: Verdict
  lies: { round: number; source: string; claimed: string; truth: string; exposed: boolean }[]
  timeline: { time: string; place: string | null; event: string }[]
  solution: { text: string; source: string; knownRound: number | null }[]
}

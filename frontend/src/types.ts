// 백엔드 GameView / CaseSummary 와 같은 모양 (backend/.../game/view/GameView.java)

export type Phase = 'CASE_INTRO' | 'INVESTIGATE' | 'REPORT' | 'FINAL_VOTE' | 'REVEAL'
export type PointStatus = 'NOT_VISITED' | 'VISITED' | 'NEW_LEAD'

export interface CaseSummary {
  caseId: string
  title: string
  summary: string
  difficulty: number
  estMinutes: number
  rounds: number
  mapName: string
  playerCount: number
  jobNames: string[]
}

export interface GameView {
  gameId: string
  phase: Phase
  round: number
  rounds: number
  apPerRound: number
  caseInfo: CaseInfo
  turn: TurnView | null
  location: LocationView | null
  notebook: Note[]
  reports: ReportView[]
  reportCandidates: Note[]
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
  jobs: { jobId: string; name: string; description: string }[]
  startRoomName: string
}

export interface TurnView {
  jobId: string
  jobName: string
  jobDescription: string
  ap: number
  turnNumber: number
  totalTurns: number
}

export interface LocationView {
  roomId: string
  roomName: string
  description: string
  exits: { roomId: string; name: string }[]
  points: { pointId: string; name: string; description: string; status: PointStatus }[]
  npcs: { npcId: string; name: string; status: PointStatus }[]
}

export interface Note {
  clueId: string
  text: string
  source: string
  round: number
  origin: 'MINE' | 'SHARED'
  sharedBy: string | null
  isPublic: boolean
}

export interface ReportView {
  round: number
  jobId: string
  jobName: string
  clues: { clueId: string; text: string; source: string }[]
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
}

export interface Verdict {
  chosen: string
  answer: string
  correct: boolean
}

export interface RevealView {
  investigatorsWin: boolean
  bonusCount: number
  culprit: Verdict
  motive: Verdict
  method: Verdict
  timeline: { time: string; place: string | null; event: string }[]
  solution: { text: string; source: string; sharedRound: number | null }[]
}

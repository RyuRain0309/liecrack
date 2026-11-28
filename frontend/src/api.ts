import type { CaseSummary, GameView } from './types'

export class ApiError extends Error {
  readonly code: string

  constructor(code: string, message: string) {
    super(message)
    this.code = code
  }
}

async function request<T>(method: 'GET' | 'POST', path: string, body?: unknown): Promise<T> {
  const res = await fetch(`/api${path}`, {
    method,
    headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const data: unknown = await res.json().catch(() => null)
  if (!res.ok) {
    const err = (data ?? {}) as { code?: string; message?: string }
    throw new ApiError(err.code ?? `HTTP_${res.status}`, err.message ?? res.statusText)
  }
  return data as T
}

/**
 * 대화(채팅) 한 번. suggestion(추천 질문 id)이나 clueId(수첩 단서 첨부)가 있으면 사건 데이터로 답이 정해지고
 * AI는 말투만 입힌다. 문장만 보내면 AI가 인물을 연기한다.
 */
export interface TalkRequest {
  npcId: string
  message?: string
  suggestion?: string
  clueId?: string
  /** 첨부한 단서를 [모순 지적]으로 내민다(용의자에게만. 틀리면 신뢰도 -1) */
  pointOut?: boolean
}

const game = (id: string, action: string, body?: unknown) =>
  request<GameView>('POST', `/games/${id}/${action}`, body ?? {})

export const api = {
  listCases: () => request<CaseSummary[]>('GET', '/cases'),
  createGame: (caseId: string) => request<GameView>('POST', '/games', { caseId }),
  getGame: (id: string) => request<GameView>('GET', `/games/${id}`),
  start: (id: string) => game(id, 'start'),
  move: (id: string, roomId: string) => game(id, 'move', { roomId }),
  investigate: (id: string, pointId: string) => game(id, 'investigate', { pointId }),
  /** 채팅 한 마디. 첨부한 단서를 [모순 지적]으로 내밀면 point-out으로 보낸다 */
  talk: (id: string, { pointOut, ...req }: TalkRequest) =>
    pointOut && req.clueId
      ? game(id, 'point-out', { npcId: req.npcId, evidenceId: req.clueId, message: req.message })
      : game(id, 'talk', req),
  /** 채팅의 [모순 지적]: 증거를 첨부해 그 사람에게 내민다. 어느 증언과 어긋나는지는 서버가 찾는다 */
  pointOut: (id: string, npcId: string, evidenceId: string, message?: string) =>
    game(id, 'point-out', { npcId, evidenceId, message }),
  beginAccusation: (id: string) => game(id, 'accusation/begin'),
  cancelAccusation: (id: string) => game(id, 'accusation/cancel'),
  retreat: (id: string) => game(id, 'accusation/retreat'),
  accuse: (id: string, culpritNpcId: string) => game(id, 'accuse', { culpritNpcId }),
  /** 실패한 판을 조사로 돌아가 다시(단서는 그대로, 신뢰도는 다시 채우고 최후의 반론은 처음부터) */
  retry: (id: string) => game(id, 'retry'),
  /** 실패한 판의 진상 보기(그 뒤로는 다시 할 수 없다) */
  giveUp: (id: string) => game(id, 'give-up'),
  /** 지금 반론에 증거 내밀기. 판정은 증거로만 하고 message(탐정이 쓴 말)는 대사로 남는다 */
  rebut: (id: string, evidenceId: string, message?: string) => game(id, 'rebut', { evidenceId, message }),
  /** 대결 중 증거 없이 말하기: AI가 지목당한 사람을 연기해 받아친다(판정 없음) */
  confrontTalk: (id: string, message: string) => game(id, 'accusation/talk', { message }),
}

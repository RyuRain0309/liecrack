import type { CaseSummary, GameView, Topic } from './types'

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

const game = (id: string, action: string, body?: unknown) =>
  request<GameView>('POST', `/games/${id}/${action}`, body ?? {})

export const api = {
  listCases: () => request<CaseSummary[]>('GET', '/cases'),
  createGame: (caseId: string) => request<GameView>('POST', '/games', { caseId }),
  getGame: (id: string) => request<GameView>('GET', `/games/${id}`),
  start: (id: string) => game(id, 'start'),
  move: (id: string, roomId: string) => game(id, 'move', { roomId }),
  investigate: (id: string, pointId: string) => game(id, 'investigate', { pointId }),
  ask: (id: string, npcId: string, topic: Topic) => game(id, 'ask', { npcId, topic }),
  askAbout: (id: string, npcId: string, clueId: string) => game(id, 'ask-about', { npcId, clueId }),
  analyze: (id: string, npcId: string, clueId: string) => game(id, 'analyze', { npcId, clueId }),
  advise: (id: string, npcId: string) => game(id, 'advise', { npcId }),
  chat: (id: string, npcId: string, message: string) => game(id, 'chat', { npcId, message }),
  contradict: (id: string, statementId: string, evidenceId: string) =>
    game(id, 'contradict', { statementId, evidenceId }),
  beginAccusation: (id: string) => game(id, 'accusation/begin'),
  cancelAccusation: (id: string) => game(id, 'accusation/cancel'),
  retreat: (id: string) => game(id, 'accusation/retreat'),
  accuse: (id: string, culpritNpcId: string) => game(id, 'accuse', { culpritNpcId }),
  rebut: (id: string, evidenceId: string) => game(id, 'rebut', { evidenceId }),
}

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

const game = (id: string, action: string, body?: unknown) =>
  request<GameView>('POST', `/games/${id}/${action}`, body ?? {})

export const api = {
  listCases: () => request<CaseSummary[]>('GET', '/cases'),
  createGame: (caseId: string, jobId: string) => request<GameView>('POST', '/games', { caseId, jobId }),
  getGame: (id: string) => request<GameView>('GET', `/games/${id}`),
  start: (id: string) => game(id, 'start'),
  move: (id: string, roomId: string) => game(id, 'move', { roomId }),
  investigate: (id: string, pointId: string) => game(id, 'investigate', { pointId }),
  talk: (id: string, npcId: string) => game(id, 'talk', { npcId }),
  endTurn: (id: string) => game(id, 'end-turn'),
  report: (id: string, clueIds: string[]) => game(id, 'report', { clueIds }),
  challenge: (id: string, entryId: number) => game(id, 'challenge', { entryId }),
  proceed: (id: string) => game(id, 'proceed'),
  accuse: (id: string, culpritNpcId: string, motiveId: string, methodId: string, insiderJobId: string) =>
    game(id, 'accuse', { culpritNpcId, motiveId, methodId, insiderJobId }),
}

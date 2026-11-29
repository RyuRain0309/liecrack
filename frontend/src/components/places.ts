import type { Note, Person, PlanView } from '../types'

/** 물증이 나온 방 */
export interface Place {
  roomId: string
  name: string
}

/**
 * 물증이 나온 방: 조사 지점에서 얻었으면 그 지점의 방, 감정 결과면 맡긴 물증이 나온 방
 * (증언을 감정했으면 감정한 승무원이 있는 방). 평면도가 없거나 찾지 못하면 null.
 */
export function placeOf(n: Note, notes: Note[], plan: PlanView | null | undefined, people: Person[]): Place | null {
  if (!plan) return null
  const room = (roomId: string | undefined) => {
    const r = plan.rooms.find((x) => x.roomId === roomId)
    return r ? { roomId: r.roomId, name: r.name } : null
  }
  if (n.sourceType === 'POINT') return room(plan.rooms.find((r) => r.points.some((p) => p.pointId === n.pointId))?.roomId)
  if (n.sourceType === 'ANALYSIS') {
    const input = notes.find((x) => x.clueId === n.about)
    if (input?.kind === 'EVIDENCE' && input.clueId !== n.clueId) return placeOf(input, notes, plan, people)
    return room(people.find((p) => p.npcId === n.npcId)?.roomId)
  }
  return null
}

/** 방마다 묶는다. 처음 얻은 물증의 순서대로, 방을 알 수 없는 것은 맨 뒤에 */
export function groupByPlace(
  list: Note[],
  notes: Note[],
  plan: PlanView | null | undefined,
  people: Person[],
): { key: string; place: Place | null; list: Note[] }[] {
  const groups: { key: string; place: Place | null; list: Note[] }[] = []
  for (const n of list) {
    const place = placeOf(n, notes, plan, people)
    const key = place?.roomId ?? ''
    const g = groups.find((x) => x.key === key)
    if (g) g.list.push(n)
    else groups.push({ key, place, list: [n] })
  }
  return [...groups.filter((g) => g.key), ...groups.filter((g) => !g.key)]
}

/** 감정 결과를 맡긴 물증 바로 뒤로 옮긴다(나머지는 얻은 순서 그대로). 단서 고르기 창처럼 감정 결과를 접지 않고 늘어놓을 때 쓴다 */
export function resultsAfterInputs(list: Note[], notes: Note[]): Note[] {
  const at = new Map(notes.map((n, i) => [n.clueId, i]))
  const rootOf = (n: Note, depth = 0): Note => {
    const input = notes.find((x) => x.clueId === n.about)
    return input?.kind === 'EVIDENCE' && depth < notes.length ? rootOf(input, depth + 1) : n
  }
  const key = (n: Note) => [at.get(rootOf(n).clueId) ?? 0, at.get(n.clueId) ?? 0]
  return [...list].sort((a, b) => {
    const [ra, ia] = key(a)
    const [rb, ib] = key(b)
    return ra - rb || ia - ib
  })
}

import { useEffect, useState } from 'react'
import type { ClueKind, Note, Person, PlanView } from '../types'
import { personSprite } from '../world/look'
import { Face } from './Face'
import { ClueImage } from './ClueImage'
import { groupByPlace } from './places'
import { RoomMap } from './RoomMap'

interface CardProps {
  note: Note
  victimPointId?: string
  /** 큰 그림과 본문 전체(수첩·조사 결과). 아니면 작은 그림과 본문 두 줄 */
  full?: boolean
  /** 말한 사람별 묶음 안: 제목 앞의 "이름: "을 뗀다 */
  speakerName?: string
  /** 방별 묶음 안: 출처 앞의 "방 이름 · "을 떼고 찾은 자리만 적는다 */
  placeName?: string
  /** 모순을 짚어 고쳐진 말: 제목과 본문에 줄을 긋는다 */
  struck?: boolean
}

/** 단서 카드: 그림(찾은 자리 또는 말한 사람) + 제목 + 물증·증언과 출처 + 본문 */
export function ClueCard({ note: n, victimPointId, full, speakerName, placeName, struck }: CardProps) {
  const prefix = speakerName ? `${speakerName}: ` : null
  const title = prefix && n.title.startsWith(prefix) ? n.title.slice(prefix.length) : n.title
  const at = placeName ? `${placeName} · ` : null
  const source = at && n.source.startsWith(at) ? n.source.slice(at.length) : n.source
  return (
    <div className={struck ? 'clue-card struck' : 'clue-card'}>
      <ClueImage note={n} victimPointId={victimPointId} size={full ? 'large' : 'small'} />
      <span className="clue-card-body">
        <span className="clue-title">{title}</span>
        <span className="note-meta">
          {n.kind === 'EVIDENCE' ? '물증' : '증언'} · {source}
          {n.broken && <span className="mark-broken"> · 모순을 짚음</span>}
        </span>
        <span className={full ? 'clue-text' : 'clue-text clamp'}>{n.text}</span>
      </span>
    </div>
  )
}

type Filter = 'ALL' | ClueKind

const FILTERS: { value: Filter; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'EVIDENCE', label: '물증' },
  { value: 'TESTIMONY', label: '증언' },
]

/** 증언을 말한 사람: 대화·자백이면 말한 인물, 없으면 단서 그림의 얼굴 */
function speakerOf(n: Note): string | null {
  return n.speakerNpcId ?? n.npcId
}

/**
 * 수첩의 단서 칸. 감정 결과는 맡긴 단서 아래에 접어 둔다.
 * 전체: 물증을 나온 방별로(작은 평면도에 그 방을 밝힌 머리 줄), 다음에 증언을 말한 사람별로 묶는다.
 * 물증: 방별 묶음만(증언에 딸린 감정 결과는 감정한 승무원의 방에 꺼내 보인다). 증언: 사람별 묶음만.
 * 처음에는 첫 방 묶음만 펼쳐 둔다.
 */
export function ClueList({
  notes,
  people,
  plan,
  focusWho,
  victimPointId,
  full,
  empty,
}: {
  notes: Note[]
  people: Person[]
  /** 물증이 나온 방을 찾고 작은 평면도를 그린다. 없으면 방별로 묶지 않는다 */
  plan?: PlanView | null
  /** 이 사람의 증언 묶음을 펼친 채로, 증언만 걸러 열고 그 자리로 옮긴다(용의자 칸에서 넘어올 때) */
  focusWho?: string | null
  victimPointId?: string
  full?: boolean
  empty: string
}) {
  const [filter, setFilter] = useState<Filter>(focusWho ? 'TESTIMONY' : 'ALL')
  const [open, setOpen] = useState<ReadonlySet<string>>(() => {
    if (focusWho) return new Set([`who-${focusWho}`])
    const first = groupByPlace(notes.filter((n) => n.kind === 'EVIDENCE' && !n.about), notes, plan, people)[0]
    return new Set(first ? [`room-${first.key}`] : [])
  })
  useEffect(() => {
    if (focusWho) document.getElementById(`head-${focusWho}`)?.scrollIntoView({ block: 'nearest' })
  }, [focusWho])
  if (notes.length === 0) return <p className="muted">{empty}</p>

  const byId = new Map(notes.map((n) => [n.clueId, n]))
  const parentOf = (n: Note) => (n.about ? byId.get(n.about) : undefined)
  const results = new Map<string, Note[]>()
  for (const n of notes) {
    const parent = parentOf(n)
    if (parent) results.set(parent.clueId, [...(results.get(parent.clueId) ?? []), n])
  }
  // 모순을 짚어 고쳐진 증언 → 그 뒤에 털어놓은 말(답글)
  const replies = new Map<string, Note[]>()
  for (const n of notes) {
    if (n.corrects && byId.has(n.corrects) && !parentOf(n)) replies.set(n.corrects, [...(replies.get(n.corrects) ?? []), n])
  }
  const isReply = (n: Note) => !!n.corrects && byId.has(n.corrects)
  const roots = notes.filter((n) => !parentOf(n) && !isReply(n))
  const toggle = (id: string) =>
    setOpen((o) => {
      const next = new Set(o)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })

  // 물증: 맨 위 물증(감정 결과는 그 아래에), 물증 칸에서는 증언에 딸린 감정 결과(물증)도 따로 꺼낸다
  const evidence = notes.filter((n) => n.kind === 'EVIDENCE' && (!parentOf(n) || parentOf(n)?.kind !== 'EVIDENCE'))
  const evidenceRoots = filter === 'EVIDENCE' ? evidence : roots.filter((n) => n.kind === 'EVIDENCE')
  const places = groupByPlace(evidenceRoots, notes, plan, people)
  /** 묶음의 물증 수: 맨 위 물증과 그 아래 감정 결과 */
  const countOf = (list: Note[]) => list.reduce((k, n) => k + 1 + (results.get(n.clueId)?.length ?? 0), 0)

  // 증언: 말한 사람별(용의자 먼저, 사람 목록 순서)
  const order = new Map(people.map((p, i) => [p.npcId, (p.suspect ? 0 : 1000) + i]))
  const groups = new Map<string, Note[]>()
  for (const n of roots) {
    if (n.kind !== 'TESTIMONY') continue
    const who = speakerOf(n) ?? ''
    groups.set(who, [...(groups.get(who) ?? []), n])
  }
  const groupList = [...groups.entries()].sort(([a], [b]) => (order.get(a) ?? 9999) - (order.get(b) ?? 9999))

  const card = (n: Note, nested: boolean, speakerName?: string, reply = false, placeName?: string) => {
    const sub = nested ? (results.get(n.clueId) ?? []) : []
    const answers = nested ? (replies.get(n.clueId) ?? []) : []
    const expanded = open.has(n.clueId)
    return (
      <li key={n.clueId} className={reply ? 'clue-reply' : undefined}>
        {reply && (
          <span className="reply-mark" aria-label="고쳐 말함">
            ㄴ
          </span>
        )}
        <div className="clue-reply-body">
          <ClueCard
            note={n}
            victimPointId={victimPointId}
            full={full}
            speakerName={speakerName}
            placeName={placeName}
            struck={n.broken && answers.length > 0}
          />
        {sub.length > 0 && (
          <>
            <button
              className="clue-sub-toggle"
              aria-expanded={expanded}
              aria-controls={`sub-${n.clueId}`}
              onClick={() => toggle(n.clueId)}
            >
              <span className="caret" aria-hidden="true">
                {expanded ? '▾' : '▸'}
              </span>
              감정 결과 {sub.length}
            </button>
            {expanded && (
              <ul className="clue-sub" id={`sub-${n.clueId}`}>
                {sub.map((r) => (
                  <li key={r.clueId}>
                    <ClueCard note={r} victimPointId={victimPointId} full={full} />
                  </li>
                ))}
              </ul>
            )}
          </>
        )}
          {answers.length > 0 && (
            <ul className="clue-replies">{answers.map((r) => card(r, true, speakerName, true))}</ul>
          )}
        </div>
      </li>
    )
  }

  return (
    <>
      <div className="filters" role="group" aria-label="단서 거르기">
        {FILTERS.map((f) => (
          <button key={f.value} className="link" aria-pressed={filter === f.value} onClick={() => setFilter(f.value)}>
            {f.label}
          </button>
        ))}
      </div>
      {filter !== 'TESTIMONY' && (
        <section className="clue-section" aria-label="물증">
          {filter === 'ALL' && (
            <h3 className="clue-section-title">물증 {places.reduce((k, g) => k + countOf(g.list), 0)}</h3>
          )}
          {places.length === 0 ? (
            <p className="muted small">아직 물증이 없다.</p>
          ) : (
            <ul className="speaker-groups">
              {places.map(({ key, place, list }) => {
                const id = `room-${key}`
                const expanded = open.has(id)
                return (
                  <li key={id} className="speaker-group">
                    <button className="speaker-head" aria-expanded={expanded} aria-controls={id} onClick={() => toggle(id)}>
                      <span className="caret" aria-hidden="true">
                        {expanded ? '▾' : '▸'}
                      </span>
                      {plan && place && <RoomMap plan={plan} roomId={place.roomId} />}
                      <span className="speaker-name">{place?.name ?? '그 밖의 물증'}</span>
                      <span className="speaker-count">물증 {countOf(list)}</span>
                    </button>
                    {expanded && (
                      <ul className="clue-list speaker-clues" id={id}>
                        {list.map((n) => card(n, true, undefined, false, place?.name))}
                      </ul>
                    )}
                  </li>
                )
              })}
            </ul>
          )}
        </section>
      )}
      {filter !== 'EVIDENCE' && (
        <section className="clue-section" aria-label="증언">
          {filter === 'ALL' && (
            <h3 className="clue-section-title">증언 {notes.filter((n) => n.kind === 'TESTIMONY').length}</h3>
          )}
          {groupList.length === 0 ? (
            <p className="muted small">아직 증언이 없다.</p>
          ) : (
            <ul className="speaker-groups">
              {groupList.map(([who, list]) => {
                const person = people.find((p) => p.npcId === who)
                const key = `who-${who}`
                const expanded = open.has(key)
                const all = notes.filter((n) => n.kind === 'TESTIMONY' && (speakerOf(n) ?? '') === who)
                const broken = all.filter((n) => n.broken).length
                return (
                  <li key={key} className="speaker-group">
                    <button
                      id={`head-${who}`}
                      className="speaker-head"
                      aria-expanded={expanded}
                      aria-controls={key}
                      onClick={() => toggle(key)}
                    >
                      <span className="caret" aria-hidden="true">
                        {expanded ? '▾' : '▸'}
                      </span>
                      {who && <Face sprite={personSprite(who)} size="tiny" />}
                      <span className="speaker-name">{person?.name ?? '그 밖의 증언'}</span>
                      <span className="muted small">
                        {person ? (person.suspect ? '용의자' : person.title) : ''}
                      </span>
                      <span className="speaker-count">
                        증언 {all.length}
                        {broken > 0 && <span className="mark-broken"> · 모순 {broken}</span>}
                      </span>
                    </button>
                    {expanded && (
                      <ul className="clue-list speaker-clues" id={key}>
                        {list.map((n) => card(n, true, person?.name))}
                      </ul>
                    )}
                  </li>
                )
              })}
            </ul>
          )}
        </section>
      )}
    </>
  )
}

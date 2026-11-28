import { useState } from 'react'
import type { ClueKind, Note } from '../types'
import { ClueImage } from './ClueImage'

interface CardProps {
  note: Note
  victimPointId?: string
  /** 큰 그림과 본문 전체(수첩·조사 결과). 아니면 작은 그림과 본문 두 줄 */
  full?: boolean
}

/** 단서 카드: 그림(찾은 자리 또는 말한 사람) + 제목 + 물증·증언과 출처 + 본문 */
export function ClueCard({ note: n, victimPointId, full }: CardProps) {
  return (
    <div className="clue-card">
      <ClueImage note={n} victimPointId={victimPointId} size={full ? 'large' : 'small'} />
      <span className="clue-card-body">
        <span className="clue-title">{n.title}</span>
        <span className="note-meta">
          {n.kind === 'EVIDENCE' ? '물증' : '증언'} · {n.source}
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

/** 수첩의 단서 칸: 물증·증언 거르기와 단서 카드 목록. 감정 결과는 맡긴 단서 아래에 접어 둔다 */
export function ClueList({
  notes,
  victimPointId,
  full,
  empty,
}: {
  notes: Note[]
  victimPointId?: string
  full?: boolean
  empty: string
}) {
  const [filter, setFilter] = useState<Filter>('ALL')
  const [open, setOpen] = useState<ReadonlySet<string>>(() => new Set())
  if (notes.length === 0) return <p className="muted">{empty}</p>

  const have = new Set(notes.map((n) => n.clueId))
  const results = new Map<string, Note[]>()
  for (const n of notes) {
    if (n.about && have.has(n.about)) results.set(n.about, [...(results.get(n.about) ?? []), n])
  }
  // 맨 위 줄은 다른 단서에 딸리지 않은 단서. 거를 때는 그 단서나 딸린 결과 중 하나라도 맞으면 보인다
  const roots = notes.filter((n) => !(n.about && have.has(n.about)))
  const matches = (n: Note) => n.kind === filter || (results.get(n.clueId) ?? []).some((r) => r.kind === filter)
  const shown = filter === 'ALL' ? roots : roots.filter(matches)
  const toggle = (id: string) =>
    setOpen((o) => {
      const next = new Set(o)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })

  return (
    <>
      <div className="filters" role="group" aria-label="단서 거르기">
        {FILTERS.map((f) => (
          <button key={f.value} className="link" aria-pressed={filter === f.value} onClick={() => setFilter(f.value)}>
            {f.label}
          </button>
        ))}
      </div>
      <ul className="clue-list">
        {shown.map((n) => {
          const sub = results.get(n.clueId) ?? []
          const expanded = open.has(n.clueId)
          return (
            <li key={n.clueId}>
              <ClueCard note={n} victimPointId={victimPointId} full={full} />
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
            </li>
          )
        })}
      </ul>
    </>
  )
}

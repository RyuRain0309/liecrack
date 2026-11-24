import { useState } from 'react'
import type { ClueKind, Note } from '../types'

type Filter = 'ALL' | ClueKind

const FILTERS: { value: Filter; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'EVIDENCE', label: '물증' },
  { value: 'TESTIMONY', label: '증언' },
]

/** 수첩: 얻은 순서대로. 깨진 증언은 표시한다. */
export function Notebook({ notes }: { notes: Note[] }) {
  const [filter, setFilter] = useState<Filter>('ALL')
  if (notes.length === 0) {
    return <p className="muted">아직 수첩이 비어 있다. 조사 지점을 살피거나 사람들에게 물어보자.</p>
  }
  const shown = filter === 'ALL' ? notes : notes.filter((n) => n.kind === filter)
  return (
    <>
      <div className="filters" role="group" aria-label="수첩 거르기">
        {FILTERS.map((f) => (
          <button
            key={f.value}
            className="link"
            aria-pressed={filter === f.value}
            onClick={() => setFilter(f.value)}
          >
            {f.label}
          </button>
        ))}
      </div>
      <ol className="notes">
        {shown.map((n) => (
          <li key={n.clueId}>
            <p>
              <strong>{n.title}</strong>
            </p>
            <p>{n.text}</p>
            <p className="note-meta">
              {n.kind === 'EVIDENCE' ? '물증' : '증언'} · {n.source}
              {n.broken && <span className="mark-broken"> · 모순을 짚음</span>}
            </p>
          </li>
        ))}
      </ol>
    </>
  )
}

import { useState } from 'react'
import type { ClueKind, Note } from '../types'
import { ClueImage } from './ClueImage'

interface CardProps {
  note: Note
  victimPointId?: string
  /** 본문까지 보여 줄지(수첩). 고르기 창에서는 두 줄까지 */
  full?: boolean
  /** 있으면 누를 수 있는 카드(고르기) */
  onPick?: () => void
  disabled?: boolean
}

/** 단서 카드: 그림(찾은 자리 또는 말한 사람) + 제목 + 물증·증언과 출처 + 본문 */
export function ClueCard({ note: n, victimPointId, full, onPick, disabled }: CardProps) {
  const body = (
    <>
      <ClueImage note={n} victimPointId={victimPointId} size={full ? 'large' : 'small'} />
      <span className="clue-card-body">
        <span className="clue-title">{n.title}</span>
        <span className="note-meta">
          {n.kind === 'EVIDENCE' ? '물증' : '증언'} · {n.source}
          {n.broken && <span className="mark-broken"> · 모순을 짚음</span>}
        </span>
        <span className={full ? 'clue-text' : 'clue-text clamp'}>{n.text}</span>
      </span>
    </>
  )
  if (!onPick) return <div className="clue-card">{body}</div>
  return (
    <button className="clue-card pick" disabled={disabled} onClick={onPick}>
      {body}
    </button>
  )
}

type Filter = 'ALL' | ClueKind

const FILTERS: { value: Filter; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'EVIDENCE', label: '물증' },
  { value: 'TESTIMONY', label: '증언' },
]

/** 물증·증언 거르기와 단서 카드 목록. 수첩과 고르기 창이 함께 쓴다. */
export function ClueList({
  notes,
  victimPointId,
  full,
  onPick,
  empty,
}: {
  notes: Note[]
  victimPointId?: string
  full?: boolean
  onPick?: (clueId: string) => void
  empty: string
}) {
  const [filter, setFilter] = useState<Filter>('ALL')
  if (notes.length === 0) return <p className="muted">{empty}</p>
  const shown = filter === 'ALL' ? notes : notes.filter((n) => n.kind === filter)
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
        {shown.map((n) => (
          <li key={n.clueId}>
            <ClueCard
              note={n}
              victimPointId={victimPointId}
              full={full}
              onPick={onPick ? () => onPick(n.clueId) : undefined}
            />
          </li>
        ))}
      </ul>
    </>
  )
}

interface PickerProps {
  title: string
  /** 제목 아래 한 줄 안내 */
  note?: string
  notes: Note[]
  /** 고를 수 없는 단서(이미 헛짚은 증거, 지적하는 증언 자신) */
  exclude?: string[]
  victimPointId?: string
  onPick: (clueId: string) => void
  onCancel: () => void
}

/** 단서 고르기 창: 수첩의 단서를 그림 카드로 보여 주고 하나를 누르면 고른다(첨부, 모순 지적, 반론 깨기). */
export function CluePickerPanel({ title, note, notes, exclude = [], victimPointId, onPick, onCancel }: PickerProps) {
  const usable = notes.filter((n) => !exclude.includes(n.clueId))
  return (
    <section className="clue-picker" aria-label={title}>
      <div className="overlay-head">
        <div>
          <h2>{title}</h2>
          {note && <p className="muted small">{note}</p>}
        </div>
        <button className="btn" onClick={onCancel}>
          닫기
        </button>
      </div>
      <ClueList notes={usable} victimPointId={victimPointId} onPick={onPick} empty="수첩에 고를 단서가 없다." />
    </section>
  )
}

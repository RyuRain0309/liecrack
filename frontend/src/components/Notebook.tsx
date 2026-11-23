import type { Note } from '../types'

/** 플레이어가 직접 찾은 단서 */
export function Notebook({ notes }: { notes: Note[] }) {
  if (notes.length === 0) {
    return <p className="muted">아직 찾은 단서가 없다.</p>
  }
  return (
    <ul className="notes">
      {notes.map((n) => (
        <li key={n.clueId}>
          <p>{n.text}</p>
          <p className="note-meta">
            {n.source} · {n.round}라운드{n.isPublic ? ' · 공개됨' : ''}
          </p>
        </li>
      ))}
    </ul>
  )
}

import { iGa } from '../josa'
import type { Note } from '../types'

interface Props {
  notes: Note[]
  /** 차례인 직업 시점이면 '내가 찾은 단서'와 '공유받은 단서'를 나눈다 */
  split?: boolean
}

export function Notebook({ notes, split = true }: Props) {
  if (notes.length === 0) {
    return <p className="muted">아직 아는 단서가 없다.</p>
  }
  if (!split) {
    return <NoteList notes={notes} />
  }
  const mine = notes.filter((n) => n.origin === 'MINE')
  const shared = notes.filter((n) => n.origin === 'SHARED')
  return (
    <>
      <h3>내가 찾은 단서 ({mine.length})</h3>
      {mine.length > 0 ? <NoteList notes={mine} /> : <p className="muted">없음</p>}
      <h3>공유받은 단서 ({shared.length})</h3>
      {shared.length > 0 ? <NoteList notes={shared} /> : <p className="muted">없음</p>}
    </>
  )
}

function NoteList({ notes }: { notes: Note[] }) {
  return (
    <ul className="notes">
      {notes.map((n) => (
        <li key={n.clueId}>
          <p>{n.text}</p>
          <p className="note-meta">{meta(n)}</p>
        </li>
      ))}
    </ul>
  )
}

function meta(n: Note): string {
  if (n.origin === 'SHARED') {
    return `${n.source} · ${n.round}라운드에 ${iGa(n.sharedBy ?? '누군가')} 공유`
  }
  return `${n.source} · ${n.round}라운드${n.isPublic ? ' · 공유함' : ''}`
}

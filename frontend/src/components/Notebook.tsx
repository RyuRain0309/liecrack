import { type ReactNode, useState } from 'react'
import type { CaseInfo, ClueKind, Note, Person } from '../types'
import { personSprite } from '../world/look'
import { Face } from './Face'

type Tab = 'CASE' | 'PEOPLE' | 'CLUES'
type Filter = 'ALL' | ClueKind

const FILTERS: { value: Filter; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'EVIDENCE', label: '물증' },
  { value: 'TESTIMONY', label: '증언' },
]

interface Props {
  caseInfo: CaseInfo
  people: Person[]
  notes: Note[]
}

/** 시신을 살펴봤는지: 시신 자리에서 얻은 단서의 출처는 발견 장소와 같은 글("VIP 스위트 · 침대")이다 */
function victimSeen(caseInfo: CaseInfo, notes: Note[]): boolean {
  return notes.some((n) => n.source === caseInfo.victimFoundAt)
}

/**
 * 수첩: 개요(사건, 피해자, 나), 인물(말을 나눈 사람), 단서(물증·증언).
 * 처음에는 브리핑만 있고, 시신을 살피고 사람들과 말을 나누며 알아낸 것이 쌓인다.
 */
export function Notebook({ caseInfo: c, people, notes }: Props) {
  const [tab, setTab] = useState<Tab>('CLUES')
  const met = people.filter((p) => p.met)
  return (
    <>
      <div className="tabs" role="tablist" aria-label="수첩 칸">
        <Tab id="CASE" current={tab} onSelect={setTab}>
          개요
        </Tab>
        <Tab id="PEOPLE" current={tab} onSelect={setTab}>
          인물 {met.length}
        </Tab>
        <Tab id="CLUES" current={tab} onSelect={setTab}>
          단서 {notes.length}
        </Tab>
      </div>
      <div role="tabpanel">
        {tab === 'CASE' && <CaseTab caseInfo={c} notes={notes} />}
        {tab === 'PEOPLE' && <PeopleTab people={met} />}
        {tab === 'CLUES' && <ClueTab notes={notes} />}
      </div>
    </>
  )
}

function Tab({
  id,
  current,
  onSelect,
  children,
}: {
  id: Tab
  current: Tab
  onSelect: (t: Tab) => void
  children: ReactNode
}) {
  return (
    <button role="tab" aria-selected={current === id} className="tab" onClick={() => onSelect(id)}>
      {children}
    </button>
  )
}

function CaseTab({ caseInfo: c, notes }: { caseInfo: CaseInfo; notes: Note[] }) {
  return (
    <ul className="notes">
      <li>
        <h3>사건</h3>
        <p>{c.intro}</p>
      </li>
      <li>
        <h3>피해자</h3>
        {victimSeen(c, notes) ? (
          <>
            <p>
              <strong>{c.victimName}</strong> · {c.victimDescription}
            </p>
            <p className="note-meta">발견 장소: {c.victimFoundAt}</p>
          </>
        ) : (
          <p className="muted">시신은 {c.victimFoundAt}에 있다. 아직 살펴보지 않았다.</p>
        )}
      </li>
      <li>
        <h3>나</h3>
        <p>
          <strong>{c.detectiveName}</strong> · {c.detectiveDescription}
        </p>
      </li>
    </ul>
  )
}

function PeopleTab({ people }: { people: Person[] }) {
  if (people.length === 0) {
    return <p className="muted">아직 말을 나눈 사람이 없다. 맵에서 사람에게 말을 걸어 보자.</p>
  }
  return (
    <ul className="notes">
      {people.map((p) => (
        <li key={p.npcId} className="person-row">
          <Face sprite={personSprite(p.npcId)} size="small" />
          <div>
            <p>
              <strong>{p.name}</strong>{' '}
              <span className="muted small">
                {p.suspect ? (p.cleared ? '용의자 · 혐의 풀림' : '용의자') : p.title} · {p.roomName}
              </span>
            </p>
            <p className="small">{p.description}</p>
            {!p.suspect && p.specialty && <p className="note-meta">감정 분야: {p.specialty}</p>}
          </div>
        </li>
      ))}
    </ul>
  )
}

/** 단서: 얻은 순서대로. 깨진 증언은 표시한다. */
function ClueTab({ notes }: { notes: Note[] }) {
  const [filter, setFilter] = useState<Filter>('ALL')
  if (notes.length === 0) {
    return <p className="muted">아직 단서가 없다. 조사 지점을 살피거나 사람들에게 물어보자.</p>
  }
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

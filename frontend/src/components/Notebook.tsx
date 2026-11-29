import { type ReactNode, useEffect, useState } from 'react'
import { ignoreKey } from '../keys'
import { play } from '../sound'
import type { CaseInfo, Note, Person, PlanView } from '../types'
import { personSprite } from '../world/look'
import { ClueList } from './ClueCard'
import { Face } from './Face'

type Tab = 'CASE' | 'SUSPECTS' | 'CLUES'

/** Q·E로 오가는 순서 */
const TABS: Tab[] = ['CASE', 'SUSPECTS', 'CLUES']

interface Props {
  caseInfo: CaseInfo
  people: Person[]
  notes: Note[]
  /** 배 평면도: 단서 칸에서 물증을 나온 방별로 묶을 때 쓴다 */
  plan: PlanView | null
}

/** 시신을 살펴봤는지: 시신 자리에서 얻은 단서의 출처는 발견 장소와 같은 글("VIP 스위트 · 침대")이다 */
function victimSeen(caseInfo: CaseInfo, notes: Note[]): boolean {
  return notes.some((n) => n.source === caseInfo.victimFoundAt)
}

/**
 * 수첩: 개요(사건, 피해자, 나, 협조자), 용의자(말을 나눈 용의자), 단서(물증, 사람별 증언).
 * 처음에는 브리핑만 있고, 시신을 살피고 사람들과 말을 나누며 알아낸 것이 쌓인다.
 */
export function Notebook({ caseInfo: c, people, notes, plan }: Props) {
  const [tab, setTab] = useState<Tab>('CLUES')
  // 용의자 칸에서 "증언" 단추로 넘어오면 그 사람의 증언 묶음을 펼쳐 보인다
  const [focusWho, setFocusWho] = useState<string | null>(null)
  const changeTab = (t: Tab) => {
    setFocusWho(null)
    setTab(t)
  }
  const showTestimony = (npcId: string) => {
    play('page')
    setFocusWho(npcId)
    setTab('CLUES')
  }
  const suspects = people.filter((p) => p.met && p.suspect)
  const helpers = people.filter((p) => p.met && !p.suspect)

  // Q는 왼쪽 칸, E는 오른쪽 칸(끝에서는 반대쪽 끝으로). 입력칸에 쓰는 중이면 쓰지 않는다
  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (e.repeat || ignoreKey(e)) return
      const step = e.code === 'KeyQ' ? -1 : e.code === 'KeyE' ? 1 : 0
      if (!step) return
      e.preventDefault()
      play('page')
      setFocusWho(null)
      setTab((t) => TABS[(TABS.indexOf(t) + step + TABS.length) % TABS.length])
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])
  return (
    <>
      <div className="tabs" role="tablist" aria-label="수첩 칸(Q·E로 이동)">
        <kbd aria-hidden="true">Q</kbd>
        <Tab id="CASE" current={tab} onSelect={changeTab}>
          개요
        </Tab>
        <Tab id="SUSPECTS" current={tab} onSelect={changeTab}>
          용의자 {suspects.length}
        </Tab>
        <Tab id="CLUES" current={tab} onSelect={changeTab}>
          단서 {notes.length}
        </Tab>
        <kbd aria-hidden="true">E</kbd>
      </div>
      <div role="tabpanel">
        {tab === 'CASE' && <CaseTab caseInfo={c} notes={notes} helpers={helpers} />}
        {tab === 'SUSPECTS' && <SuspectsTab suspects={suspects} notes={notes} onTestimony={showTestimony} />}
        {tab === 'CLUES' && (
          <ClueTab
            key={focusWho ?? ''}
            notes={notes}
            people={people}
            plan={plan}
            victimPointId={c.victimPointId}
            focusWho={focusWho}
          />
        )}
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
    <button
      role="tab"
      aria-selected={current === id}
      className="tab"
      data-sfx
      onClick={() => {
        if (current !== id) play('page')
        onSelect(id)
      }}
    >
      {children}
    </button>
  )
}

function CaseTab({ caseInfo: c, notes, helpers }: { caseInfo: CaseInfo; notes: Note[]; helpers: Person[] }) {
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
      <li>
        <h3>협조자</h3>
        {helpers.length === 0 ? (
          <p className="muted">승무원에게 말을 걸면 단서 감정을 맡기거나 조언을 구할 수 있다.</p>
        ) : (
          <ul className="helper-list">
            {helpers.map((p) => (
              <li key={p.npcId} className="person-row">
                <Face sprite={personSprite(p.npcId)} size="tiny" />
                <div>
                  <p>
                    <strong>{p.name}</strong>{' '}
                    <span className="muted small">
                      {p.title} · {p.roomName}
                    </span>
                  </p>
                  {p.specialty && <p className="note-meta">감정 분야: {p.specialty}</p>}
                </div>
              </li>
            ))}
          </ul>
        )}
      </li>
    </ul>
  )
}

function SuspectsTab({
  suspects,
  notes,
  onTestimony,
}: {
  suspects: Person[]
  notes: Note[]
  onTestimony: (npcId: string) => void
}) {
  if (suspects.length === 0) {
    return <p className="muted">아직 말을 나눈 용의자가 없다. 맵에서 사람에게 말을 걸어 보자.</p>
  }
  return (
    <ul className="notes">
      {suspects.map((p) => (
        <li key={p.npcId} className="person-row">
          <Face sprite={personSprite(p.npcId)} size="small" />
          <div className="person-text">
            <p>
              <strong>{p.name}</strong>{' '}
              <span className="muted small">
                {p.cleared ? '혐의 풀림 · ' : ''}
                {p.roomName}
              </span>
            </p>
            <p className="small">{p.description}</p>
          </div>
          <TestimonyLink npcId={p.npcId} notes={notes} onTestimony={onTestimony} />
        </li>
      ))}
    </ul>
  )
}

/** 용의자 줄 오른쪽: 그 사람의 증언으로 바로 가는 단추(증언이 없으면 없음) */
function TestimonyLink({ npcId, notes, onTestimony }: { npcId: string; notes: Note[]; onTestimony: (id: string) => void }) {
  const mine = notes.filter((n) => n.kind === 'TESTIMONY' && (n.speakerNpcId ?? n.npcId) === npcId)
  if (mine.length === 0) return null
  const broken = mine.filter((n) => n.broken).length
  return (
    <button className="btn testimony-link" data-sfx onClick={() => onTestimony(npcId)}>
      증언 {mine.length}
      {broken > 0 && <span className="mark-broken"> · 모순 {broken}</span>} ›
    </button>
  )
}

/** 단서: 물증은 나온 방별로, 증언은 말한 사람별로 묶어 그림 카드로. 깨진 증언은 표시한다. */
function ClueTab({
  notes,
  people,
  plan,
  victimPointId,
  focusWho,
}: {
  notes: Note[]
  people: Person[]
  plan: PlanView | null
  victimPointId: string
  focusWho: string | null
}) {
  return (
    <ClueList
      notes={notes}
      people={people}
      plan={plan}
      focusWho={focusWho}
      victimPointId={victimPointId}
      full
      empty="아직 단서가 없다. 조사 지점을 살피거나 사람들에게 물어보자."
    />
  )
}

import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { CONFIRM_KEYS, ignoreKey } from '../keys'
import type { Note, Person, PlanView } from '../types'
import { personSprite } from '../world/look'
import { ClueImage } from './ClueImage'
import { Face } from './Face'
import { groupByPlace, resultsAfterInputs } from './places'
import { RoomMap } from './RoomMap'

/** 칸: 물증, 용의자가 한 말, 협조자(승무원)가 한 말. Q·E로 오간다 */
type Filter = 'EVIDENCE' | 'SUSPECT' | 'HELPER'

const FILTERS: { value: Filter; label: string }[] = [
  { value: 'EVIDENCE', label: '물증' },
  { value: 'SUSPECT', label: '용의자 증언' },
  { value: 'HELPER', label: '협조자 증언' },
]

/** 증언을 한 사람 */
const speakerOf = (n: Note) => n.speakerNpcId ?? n.npcId ?? ''

/** 단서가 들어갈 칸: 물증, 아니면 말한 사람이 용의자인지로 */
function filterOf(n: Note, people: Person[]): Filter {
  if (n.kind === 'EVIDENCE') return 'EVIDENCE'
  return people.find((p) => p.npcId === speakerOf(n))?.suspect ? 'SUSPECT' : 'HELPER'
}

interface Props {
  /** 창 제목: 첨부할 단서 고르기, 맞지 않는 증거 고르기, 반론을 깨는 증거 고르기 */
  title: string
  /** 제목 아래 한 줄 안내 */
  note?: string
  /** 지금 맞서는 말(모순을 지적할 증언, 깨야 할 반론). 창 위에 띄워 두고 견주며 고른다 */
  against?: { label: string; title?: string; text: string }
  notes: Note[]
  /** 증언을 말한 사람별로 묶을 때 쓰는 인물 목록(이름, 얼굴, 용의자인지) */
  people: Person[]
  /** 배 평면도: 물증을 나온 방별로 묶고 작은 평면도에 그 방을 밝힌다. 없으면 묶지 않는다 */
  plan?: PlanView | null
  /** 고를 수 없는 단서(지적하는 증언 자신, 이미 헛짚은 증거)는 보이지 않는다 */
  exclude?: string[]
  /** 처음 고른 단서(이미 첨부한 단서). 없으면 첫 단서 */
  initial?: string
  victimPointId?: string
  /** 고른 단서로 할 일(버튼 글): 첨부하기, 이 증거로 지적하기, 이 증거 제시 */
  action: string
  /** 버튼 아래 주의(틀리면 신뢰도가 깎일 때) */
  warning?: string
  busy?: boolean
  onPick: (clueId: string) => void
  onClose: () => void
}

/**
 * 단서 고르기 창: 채팅이나 최후의 반론 위에 따로 뜬다. 왼쪽은 수첩 단서의 그림 칸, 오른쪽은 고른 단서의 큰 그림과 본문.
 * 칸은 물증 · 용의자 증언 · 협조자 증언이다. 물증은 나온 방마다(작은 평면도에 그 방을 밝힌 줄),
 * 증언은 말한 사람마다(얼굴과 이름을 단 줄) 묶는다.
 * 방향키로 고르고 Space·Enter(또는 버튼, 그림 칸 두 번 클릭)로 할 일을 한다. Q·E는 칸 옮기기, Esc는 닫기.
 * 창이 열린 동안 쓰는 키는 창이 먼저 받아 뒤(채팅 닫기, 수첩 칸 이동)로 넘기지 않는다.
 */
export function ClueModal({
  title,
  note,
  against,
  notes,
  people,
  plan,
  exclude = [],
  initial,
  victimPointId,
  action,
  warning,
  busy,
  onPick,
  onClose,
}: Props) {
  const usable = notes.filter((n) => !exclude.includes(n.clueId))
  const first = usable.find((n) => n.clueId === initial)
  const [filter, setFilter] = useState<Filter>(() => (first ? filterOf(first, people) : 'EVIDENCE'))
  const inFilter = usable.filter((n) => filterOf(n, people) === filter)
  // 물증 칸은 나온 방별로(처음 얻은 순서), 증언 칸은 말한 사람별로(인물 목록 순서) 묶는다. 방향키는 이 순서대로 옮긴다
  const order = new Map(people.map((p, i) => [p.npcId, i]))
  const groups: { key: string; list: Note[] }[] = []
  if (filter === 'EVIDENCE') {
    // 감정 결과는 맡긴 물증 바로 뒤에 둔다
    const ordered = resultsAfterInputs(inFilter, notes)
    for (const g of groupByPlace(ordered, notes, plan, people)) groups.push({ key: g.key, list: g.list })
  } else {
    for (const n of inFilter) {
      const who = speakerOf(n)
      const g = groups.find((x) => x.key === who)
      if (g) g.list.push(n)
      else groups.push({ key: who, list: [n] })
    }
    groups.sort((a, b) => (order.get(a.key) ?? 999) - (order.get(b.key) ?? 999))
  }
  const shown = groups.flatMap((g) => g.list)
  const [selected, setSelected] = useState(initial ?? '')
  const current = shown.find((n) => n.clueId === selected) ?? shown[0]
  const windowRef = useRef<HTMLDivElement>(null)
  const gridRef = useRef<HTMLDivElement>(null)

  // 열리면 창으로 포커스를 옮긴다(뒤의 입력칸에 글이 써지지 않게)
  useEffect(() => {
    windowRef.current?.focus()
  }, [])

  // 고른 칸이 늘 보이게
  useEffect(() => {
    gridRef.current?.querySelector('[aria-checked="true"]')?.scrollIntoView({ block: 'nearest' })
  }, [current?.clueId, filter])

  useEffect(() => {
    /** 그림 칸이 한 줄에 몇 개인지(위·아래 키) */
    function columns(): number {
      const grid = gridRef.current
      if (!grid) return 1
      return getComputedStyle(grid).gridTemplateColumns.split(' ').filter(Boolean).length || 1
    }
    function move(step: number) {
      if (shown.length === 0) return
      const at = current ? shown.indexOf(current) : 0
      setSelected(shown[Math.max(0, Math.min(shown.length - 1, at + step))].clueId)
    }
    function onKey(e: KeyboardEvent) {
      if (ignoreKey(e)) return
      if (e.key === 'Escape') onClose()
      else if (e.code === 'KeyQ' || e.code === 'KeyE') {
        if (!e.repeat) {
          const step = e.code === 'KeyQ' ? -1 : 1
          setFilter((f) => {
            const at = FILTERS.findIndex((x) => x.value === f)
            return FILTERS[(at + step + FILTERS.length) % FILTERS.length].value
          })
        }
      } else if (e.key === 'ArrowLeft') move(-1)
      else if (e.key === 'ArrowRight') move(1)
      else if (e.key === 'ArrowUp') move(-columns())
      else if (e.key === 'ArrowDown') move(columns())
      else if (CONFIRM_KEYS.has(e.code)) {
        if (!e.repeat && current && !busy) onPick(current.clueId)
      } else return
      e.preventDefault()
      e.stopPropagation()
    }
    // 잡기 단계에서 받아 뒤의 화면(맵·채팅·수첩)에는 넘기지 않는다
    window.addEventListener('keydown', onKey, true)
    return () => window.removeEventListener('keydown', onKey, true)
  }, [shown, current, busy, onPick, onClose])

  const nameOf = (who: string) => people.find((p) => p.npcId === who)?.name ?? '그 밖의 증언'
  const roomName = (roomId: string) => plan?.rooms.find((r) => r.roomId === roomId)?.name ?? '그 밖의 물증'
  const roleOf = (who: string) => {
    const p = people.find((x) => x.npcId === who)
    return p ? (p.suspect ? '용의자' : p.title) : ''
  }
  const count = (f: Filter) => usable.filter((n) => filterOf(n, people) === f).length
  const tile = (n: Note) => {
    const on = n.clueId === current?.clueId
    return (
      <button
        key={n.clueId}
        role="radio"
        aria-checked={on}
        tabIndex={on ? 0 : -1}
        className="clue-tile"
        onClick={() => setSelected(n.clueId)}
        onDoubleClick={() => !busy && onPick(n.clueId)}
      >
        <ClueImage note={n} victimPointId={victimPointId} />
        <span className="clue-tile-title">{tileTitle(n)}</span>
      </button>
    )
  }
  /** 사람별 묶음 안에서는 제목 앞의 "이름: "을 뗀다 */
  const tileTitle = (n: Note) => {
    if (filter === 'EVIDENCE') return n.title
    const name = people.find((p) => p.npcId === speakerOf(n))?.name
    return name && n.title.startsWith(`${name}: `) ? n.title.slice(name.length + 2) : n.title
  }

  return createPortal(
    <div className="clue-modal">
      <div className="clue-modal-window" role="dialog" aria-modal="true" aria-label={title} tabIndex={-1} ref={windowRef}>
        <div className="overlay-head">
          <div>
            <h2>{title}</h2>
            {note && <p className="muted small">{note}</p>}
          </div>
          <button className="btn" onClick={onClose}>
            닫기 <kbd>Esc</kbd>
          </button>
        </div>

        {against && (
          <div className="clue-against">
            <p className="window-label">{against.label}</p>
            {against.title && <p className="clue-title">{against.title}</p>}
            <p className="clue-text">{against.text}</p>
          </div>
        )}

        <div className="tabs" role="tablist" aria-label="단서 칸(Q·E로 이동)">
          <kbd aria-hidden="true">Q</kbd>
          {FILTERS.map((f) => (
            <button
              key={f.value}
              role="tab"
              aria-selected={filter === f.value}
              className="tab"
              onClick={() => setFilter(f.value)}
            >
              {f.label} {count(f.value)}
            </button>
          ))}
          <kbd aria-hidden="true">E</kbd>
        </div>

        <div className="clue-modal-body">
          <div className="clue-grid" ref={gridRef} role="radiogroup" aria-label="단서">
            {groups.map((g) =>
              filter === 'EVIDENCE' && !plan ? (
                g.list.map(tile)
              ) : filter === 'EVIDENCE' ? (
                <div key={g.key || 'etc'} className="clue-group" role="group" aria-label={roomName(g.key)}>
                  <p className="clue-group-head">
                    {plan && g.key && <RoomMap plan={plan} roomId={g.key} />}
                    <span className="speaker-name">{roomName(g.key)}</span>
                    <span className="speaker-count">{g.list.length}</span>
                  </p>
                  <div className="clue-group-tiles">{g.list.map(tile)}</div>
                </div>
              ) : (
                <div key={g.key || 'etc'} className="clue-group" role="group" aria-label={nameOf(g.key)}>
                  <p className="clue-group-head">
                    {g.key && <Face sprite={personSprite(g.key)} size="tiny" />}
                    <span className="speaker-name">{nameOf(g.key)}</span>
                    <span className="muted small">{roleOf(g.key)}</span>
                    <span className="speaker-count">{g.list.length}</span>
                  </p>
                  <div className="clue-group-tiles">{g.list.map(tile)}</div>
                </div>
              ),
            )}
            {shown.length === 0 && (
              <p className="muted small">{usable.length === 0 ? '수첩에 고를 단서가 없다.' : '이 칸에 고를 단서가 없다.'}</p>
            )}
          </div>

          <div className="clue-detail" aria-live="polite">
            {current && (
              <>
                <ClueImage note={current} victimPointId={victimPointId} size="xl" />
                <h3 className="clue-detail-title">{current.title}</h3>
                <p className="note-meta">
                  {current.kind === 'EVIDENCE' ? '물증' : '증언'} · {current.source}
                  {current.broken && <span className="mark-broken"> · 모순을 짚음</span>}
                </p>
                <p className="clue-text">{current.text}</p>
              </>
            )}
            <div className="clue-detail-actions">
              <button className="btn primary" disabled={!current || busy} onClick={() => current && onPick(current.clueId)}>
                {action} <kbd>Space</kbd>
              </button>
              {warning && <p className="muted small">{warning}</p>}
            </div>
          </div>
        </div>

      </div>
    </div>,
    document.body,
  )
}

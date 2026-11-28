import { useEffect, useState } from 'react'
import { CONFIRM_KEYS, ignoreKey } from '../keys'
import { play } from '../sound'
import type { Note, PlanPoint } from '../types'
import { ClueCard } from './ClueCard'

interface Props {
  point: PlanPoint
  /** 창 제목(시신 자리는 "○○의 시신") */
  name: string
  /** 이번에 살핀 결과(아직 받지 않았으면 null) */
  result: { text: string; clueIds: string[] } | null
  notes: Note[]
  victimPointId?: string
  busy: boolean
  onClose: () => void
}

/** 결과 한 장: 발견 장면(있으면) + 새 단서 카드, 또는 단서 없이 결과 글만. after는 마지막 장 아래에 붙는 실마리 */
interface Page {
  text?: string
  note?: Note
  after?: string
}

/**
 * 조사 결과를 장으로 나눈다. 결과 글은 "이름 조사:" 머리 다음에 단서마다 (발견 장면) + "· 단서 본문"이 오고,
 * 끝에 아직 얻을 수 없는 단서의 실마리 문장이 붙는다. 단서 본문은 카드로 보여 주므로 글에서 뺀다.
 * 단서가 없으면 "이름: 결과" 한 줄이고, 이름은 창 제목과 겹쳐 뺀다.
 */
function pagesOf(name: string, result: Props['result'], notes: Note[]): Page[] {
  const pages: Page[] = []
  for (const line of result ? [result] : []) {
    if (line.clueIds.length === 0) {
      pages.push({ text: line.text.startsWith(`${name}: `) ? line.text.slice(name.length + 2) : line.text })
      continue
    }
    const found = line.clueIds.map((id) => notes.find((n) => n.clueId === id))
    let scene: string[] = []
    let i = 0
    for (const row of line.text.split('\n').slice(1)) {
      if (row.startsWith('· ') && i < found.length) {
        const note = found[i++]
        pages.push(note ? { text: scene.join('\n') || undefined, note } : { text: [...scene, row].join('\n') })
        scene = []
      } else {
        scene.push(row)
      }
    }
    if (scene.length > 0) {
      const last = pages[pages.length - 1]
      if (last) last.after = scene.join('\n')
      else pages.push({ text: scene.join('\n') })
    }
  }
  return pages
}

/**
 * 조사 결과 창: 새 단서마다 한 장씩(발견 장면 + 그림 카드) 보여 주고,
 * Space·Enter(또는 Z, 아래 버튼)로 다음 장으로 넘기다가 마지막 장에서 닫는다.
 */
export function PointDialog({ point, name, result, notes, victimPointId, busy, onClose }: Props) {
  const pages = pagesOf(name, result, notes)
  const [page, setPage] = useState(0)
  const at = Math.min(page, Math.max(0, pages.length - 1))
  const last = at >= pages.length - 1
  const current = busy ? undefined : pages[at]

  // 새 단서가 적힌 장이 뜨면 단서 소리
  const note = current?.note?.clueId
  useEffect(() => {
    if (note) play('clue')
  }, [note])

  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (!CONFIRM_KEYS.has(e.code) || ignoreKey(e)) return
      e.preventDefault()
      // 누르고 있는 키의 반복은 받지 않는다(넘기다가 닫자마자 같은 곳을 다시 조사하지 않게)
      if (e.repeat || busy) return
      if (last) onClose()
      else {
        play('next')
        setPage(at + 1)
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [busy, last, at, onClose])

  return (
    <section className="dialog point bottom" aria-label={name}>
      {/* 닫기는 아래 단추(Space) 하나만 보인다. Esc로도 닫힌다(조사 화면이 받는다) */}
      <div className="dialog-head">
        <h2>{name}</h2>
      </div>
      <div className="point-body">
        {!current ? (
          <p className="dialog-text muted">{busy ? '살펴보는 중…' : point.description}</p>
        ) : (
          <>
            {current.text && <p className="dialog-text log-text">{current.text}</p>}
            {current.note && (
              <div className="found-clue">
                <p className="found-label">새 단서 · 수첩에 기록했다</p>
                <ClueCard note={current.note} victimPointId={victimPointId} full />
              </div>
            )}
            {current.after && <p className="dialog-text log-text">{current.after}</p>}
          </>
        )}
      </div>
      {!busy && (
        <div className="dialog-next">
          {pages.length > 1 && (
            <span className="muted small">
              {at + 1} / {pages.length}
            </span>
          )}
          <button
            className="btn primary"
            data-sfx
            onClick={() => {
              if (last) onClose()
              else {
                play('next')
                setPage(at + 1)
              }
            }}
          >
            {last ? '닫기' : '다음'} <kbd>Space</kbd>
          </button>
        </div>
      )}
    </section>
  )
}

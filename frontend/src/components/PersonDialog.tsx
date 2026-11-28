import { type FormEvent, useEffect, useRef, useState } from 'react'
import type { TalkRequest } from '../api'
import { gwaWa } from '../josa'
import type { Note, Person } from '../types'
import { ClueImage } from './ClueImage'
import { play } from '../sound'
import { ClueModal } from './ClueModal'
import { Face } from './Face'

type Say = Omit<TalkRequest, 'npcId'>

interface Props {
  person: Person
  sprite: string
  notes: Note[]
  /** 시신 자리(단서 그림에서 그 자리를 시신 그림으로 보여 준다) */
  victimPointId?: string
  aiEnabled: boolean
  busy: boolean
  /** @returns 보냈는지(실패하면 입력을 그대로 둔다) */
  onTalk: (say: Say) => Promise<boolean>
  onContradict: (statementId: string, evidenceId: string) => void
  onClose: () => void
}

const MAX_MESSAGE = 300

/** 단서 고르기 창이 열린 까닭: 말에 첨부하거나, 고른 증언에 맞지 않는 증거를 내밀거나 */
type Picking = { kind: 'attach' } | { kind: 'contradict'; statementId: string }

/**
 * 인물과의 채팅: 위에서부터 대화 기록, 추천 질문(오른쪽 정렬, 탐정이 할 말), 입력줄(단서 첨부 + 문장).
 * 추천 질문과 단서를 붙인 말은 사건 데이터로 답이 정해지고(AI가 있으면 말투만 입힌다), 문장만 보내면 AI가 인물을 연기한다.
 * 단서 첨부와 증언 말풍선의 모순 지적은 따로 뜨는 단서 고르기 창에서 한다(채팅은 그대로 보인다). 맞고 틀림은 서버가 판정한다.
 */
export function PersonDialog(props: Props) {
  const { person, notes, busy, aiEnabled, victimPointId } = props
  const [text, setText] = useState('')
  const [attach, setAttach] = useState('')
  const [waiting, setWaiting] = useState(false)
  /** 대답이 오기 전에 먼저 보여 주는 내 말 */
  const [pending, setPending] = useState<string | null>(null)
  const [picking, setPicking] = useState<Picking | null>(null)
  const logRef = useRef<HTMLOListElement>(null)
  const inputRef = useRef<HTMLInputElement>(null)
  const attachRef = useRef<HTMLButtonElement>(null)
  /** 첨부하고 나면 할 말을 바로 쓰거나 Enter로 보낼 수 있게 입력칸으로 */
  const focusInput = useRef(false)

  useEffect(() => {
    if (!focusInput.current) return
    focusInput.current = false
    inputRef.current?.focus()
  }, [attach])

  useEffect(() => {
    const el = logRef.current
    if (el) el.scrollTop = el.scrollHeight
  }, [person.lines.length, waiting])

  // 새로 붙은 말에 맞는 소리: 모순을 깼다 > 헛짚었다 > 새 단서 > 대답
  const heard = useRef(person.lines.length)
  useEffect(() => {
    const fresh = person.lines.slice(heard.current).filter((l) => !l.detective)
    heard.current = person.lines.length
    if (fresh.length === 0) return
    if (fresh.some((l) => l.mark === 'BROKEN')) play('broken')
    else if (fresh.some((l) => l.mark === 'MISS')) play('miss')
    else if (fresh.some((l) => l.revealed.length > 0)) play('clue')
    else play('reply')
  }, [person.lines])

  // 처음 보는 사람에게 말을 걸면 먼저 누구인지 묻는다(한 번만. 개발 모드에서 효과가 두 번 돌아도 한 번 보낸다)
  const introduced = useRef(false)
  useEffect(() => {
    if (person.met || introduced.current) return
    introduced.current = true
    void say({ suggestion: 'INTRO' })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const noteOf = (id: string) => notes.find((n) => n.clueId === id)
  const titleOf = (id: string) => noteOf(id)?.title ?? id
  /** 이 용의자의 깨지지 않은 증언이면 그 말풍선에서 지적할 수 있다 */
  const contradictable = (id: string) => {
    const n = noteOf(id)
    return !!n && n.statement && n.speakerNpcId === person.npcId && !n.broken
  }

  async function say(req: Say): Promise<boolean> {
    setPending(saidText(req))
    setWaiting(true)
    const ok = await props.onTalk(req)
    setWaiting(false)
    setPending(null)
    return ok
  }

  /** 보낸 말: 서버가 대화에 남기는 탐정의 말과 같게(추천 질문은 그 문장, 단서를 붙이면 끝에 단서 제목) */
  function saidText(req: Say): string {
    if (req.suggestion) return person.suggestions.find((s) => s.id === req.suggestion)?.question ?? ''
    if (req.clueId) {
      const ask = req.message?.trim() || (person.suspect ? '이것에 대해 아시는 게 있습니까?' : '이것 좀 봐 주시겠습니까?')
      return `${ask} (${titleOf(req.clueId)})`
    }
    return req.message?.trim() ?? ''
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    const message = text.trim()
    if (!message && !attach) return
    const ok = await say({ message: message || undefined, clueId: attach || undefined })
    if (ok) {
      setText('')
      setAttach('')
    }
  }

  function pick(clueId: string) {
    if (picking?.kind === 'contradict') {
      props.onContradict(picking.statementId, clueId)
    } else {
      focusInput.current = true
      setAttach(clueId)
    }
    setPicking(null)
  }

  function closePicker() {
    if (picking?.kind === 'attach') attachRef.current?.focus()
    setPicking(null)
  }

  const disabled = busy || waiting
  // 문장만 보내려면 AI가 있어야 한다. 단서를 붙이면 대본으로 답하므로 AI 없이도 된다.
  const canSend = !disabled && (attach !== '' || (aiEnabled && text.trim() !== ''))
  const role = person.suspect ? (person.cleared ? '용의자 · 혐의 풀림' : '용의자') : person.title
  // 자기소개를 듣기 전에는 이름도 직함도 모른다: 이름 칸은 ???, 문장에서는 "이 사람"
  const name = person.met ? person.name : '???'
  const who = person.met ? person.name : '이 사람'
  const attached = attach ? noteOf(attach) : undefined
  const pickingStatement = picking?.kind === 'contradict' ? noteOf(picking.statementId) : undefined

  return (
    <section className="dialog chat" aria-label={`${gwaWa(who)} 대화`}>
      <div className="dialog-head">
        <Face sprite={props.sprite} />
        <div>
          <h2>{name}</h2>
          <p className="muted small">{person.met ? `${role} · ${person.roomName}` : person.roomName}</p>
          {/* 승무원은 감정 분야(단서를 첨부해 보내면 감정을 맡긴다). 수첩 인물 칸과 같은 줄 */}
          {person.met && !person.suspect && person.specialty && (
            <p className="note-meta">감정 분야: {person.specialty}</p>
          )}
        </div>
        <button className="btn dialog-close" onClick={props.onClose} aria-label="대화 닫기">
          닫기 <kbd>Esc</kbd>
        </button>
      </div>

      <ol className="chat-log" ref={logRef} aria-label={`${gwaWa(who)} 나눈 대화`} aria-live="polite">
        {person.lines.map((l, i) => (
          <li key={i} className={l.detective ? 'bubble me' : 'bubble'}>
            {l.mark === 'BROKEN' && <span className="mark-broken">모순을 짚었다</span>}
            {l.mark === 'MISS' && <span className="mark-miss">헛짚었다 · 신뢰도 -1</span>}
            <p className="log-text">{l.text}</p>
            {l.revealed.length > 0 && <p className="note-meta">수첩에 기록: {l.revealed.map(titleOf).join(', ')}</p>}
            {!l.detective &&
              l.revealed.filter(contradictable).map((id) => (
                <button
                  key={id}
                  className="link bubble-action"
                  disabled={disabled}
                  onClick={() => setPicking({ kind: 'contradict', statementId: id })}
                >
                  이 증언에 모순 지적
                </button>
              ))}
          </li>
        ))}
        {waiting && pending && (
          <li className="bubble me">
            <p className="log-text">{pending}</p>
          </li>
        )}
        {waiting && <li className="bubble typing">{who}의 대답을 기다린다…</li>}
      </ol>

      <div className="chat-bottom">
        {/* 추천 질문: 탐정이 할 말이라 탐정 말풍선처럼 오른쪽에 */}
        <div className="chat-hints" role="group" aria-label="추천 질문">
          {person.suggestions.map((s) => (
            <button key={s.id} className="btn chip" disabled={disabled} onClick={() => say({ suggestion: s.id })}>
              {s.question}
            </button>
          ))}
        </div>
        {attached && (
          <div className="attachment">
            <ClueImage note={attached} victimPointId={victimPointId} />
            <span>
              <span className="note-meta">첨부한 단서</span>
              <span className="clue-title">{attached.title}</span>
            </span>
            <button className="link" disabled={disabled} onClick={() => setAttach('')} aria-label="첨부 빼기">
              빼기
            </button>
          </div>
        )}
        <form className="chat-input" onSubmit={submit}>
          <button
            type="button"
            className="btn"
            ref={attachRef}
            disabled={disabled || notes.length === 0}
            onClick={() => setPicking({ kind: 'attach' })}
          >
            단서 첨부
          </button>
          <label className="sr-only" htmlFor={`say-${person.npcId}`}>
            {who}에게 할 말
          </label>
          <input
            id={`say-${person.npcId}`}
            ref={inputRef}
            type="text"
            autoComplete="off"
            maxLength={MAX_MESSAGE}
            value={text}
            disabled={disabled || (!aiEnabled && !attach)}
            placeholder={
              attach
                ? '단서와 함께 할 말(비워도 된다)'
                : aiEnabled
                  ? '직접 묻기. 예: 22시 40분쯤 어디 계셨습니까?'
                  : 'AI가 연결되지 않아 직접 묻기는 쓸 수 없다'
            }
            onChange={(e) => setText(e.target.value)}
          />
          <button className="btn primary" type="submit" disabled={!canSend}>
            보내기
          </button>
        </form>
      </div>

      {picking?.kind === 'attach' && (
        <ClueModal
          title="첨부할 단서 고르기"
          note={
            person.suspect
              ? `${who}에게 보여 주며 물을 단서를 고른다.`
              : `${who}에게 감정을 맡기거나 보여 줄 단서를 고른다. 분야: ${person.specialty ?? '-'}`
          }
          notes={notes}
          initial={attach || undefined}
          victimPointId={victimPointId}
          action="첨부하기"
          busy={disabled}
          onPick={pick}
          onClose={closePicker}
        />
      )}
      {picking?.kind === 'contradict' && pickingStatement && (
        <ClueModal
          title="맞지 않는 증거 고르기"
          against={{ label: '모순을 지적할 증언', title: pickingStatement.title, text: pickingStatement.text }}
          notes={notes}
          exclude={[pickingStatement.clueId, ...pickingStatement.missed]}
          victimPointId={victimPointId}
          action="이 증거로 지적하기"
          warning="틀리면 신뢰도가 1 깎인다. 한 번 헛짚은 증거는 같은 증언에 다시 낼 수 없다."
          busy={disabled}
          onPick={pick}
          onClose={closePicker}
        />
      )}
    </section>
  )
}

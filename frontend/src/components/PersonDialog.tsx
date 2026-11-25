import { type FormEvent, useEffect, useRef, useState } from 'react'
import { eulReul, gwaWa, iGa } from '../josa'
import type { Note, Person, Topic } from '../types'
import { CluePicker } from './CluePicker'
import { Face } from './Face'

interface Props {
  person: Person
  sprite: string
  notes: Note[]
  aiEnabled: boolean
  busy: boolean
  onAsk: (topic: Topic) => void
  onAskAbout: (clueId: string) => void
  onChat: (message: string) => Promise<boolean>
  onContradict: (statementId: string, evidenceId: string) => void
  onAnalyze: (clueId: string) => void
  onAdvise: () => void
  onClose: () => void
}

type Mode = 'menu' | 'about' | 'chat' | 'contradict' | 'analyze'

const MAX_MESSAGE = 300

/** 인물과의 대화창: 지금까지의 대화 + 메뉴(주제 질문, 단서 보여 주기, 직접 묻기, 모순 지적 또는 감정 의뢰). */
export function PersonDialog(props: Props) {
  const { person, notes, busy } = props
  const [mode, setMode] = useState<Mode>('menu')
  const talkRef = useRef<HTMLOListElement>(null)

  useEffect(() => {
    const el = talkRef.current
    if (el) el.scrollTop = el.scrollHeight
  }, [person.lines.length])

  const titleOf = (id: string) => notes.find((n) => n.clueId === id)?.title ?? id
  const back = () => setMode('menu')

  return (
    <section className="dialog" aria-label={`${gwaWa(person.name)} 대화`}>
      <div className="dialog-head">
        <Face sprite={props.sprite} />
        <div>
          <h2>{person.name}</h2>
          <p className="muted small">
            {person.suspect ? (person.cleared ? '용의자 · 혐의 풀림' : '용의자') : person.title} · {person.roomName}
          </p>
        </div>
        <button className="btn dialog-close" onClick={props.onClose} aria-label="대화 닫기">
          닫기
        </button>
      </div>

      {person.lines.length === 0 ? (
        <p className="dialog-text">{person.description}</p>
      ) : (
        <ol className="talk dialog-talk" ref={talkRef} aria-label={`${gwaWa(person.name)} 나눈 대화`}>
          {person.lines.map((l, i) => (
            <li key={i} className={l.detective ? 'line me' : 'line'}>
              <span className="who">{l.detective ? '나' : person.name}</span>
              {l.mark === 'BROKEN' && <span className="mark-broken">모순을 짚었다</span>}
              {l.mark === 'MISS' && <span className="mark-miss">헛짚었다 · 신뢰도 -1</span>}
              <p className="log-text">{l.text}</p>
              {l.revealed.length > 0 && <p className="note-meta">수첩에 기록: {l.revealed.map(titleOf).join(', ')}</p>}
            </li>
          ))}
        </ol>
      )}

      {mode === 'menu' && (
        <div className="dialog-menu">
          {person.topics.map((t) => (
            <button key={t.topic} className="btn" disabled={busy} onClick={() => props.onAsk(t.topic)}>
              {t.label}
              {t.progress === 'NEW_LEAD' && <span className="status-new"> · 새로 물을 것</span>}
            </button>
          ))}
          <button className="btn" disabled={busy} onClick={() => setMode('about')}>
            단서 보여 주기
          </button>
          {props.aiEnabled && (
            <button className="btn" disabled={busy} onClick={() => setMode('chat')}>
              직접 묻기
            </button>
          )}
          {person.suspect ? (
            <button className="btn" disabled={busy} onClick={() => setMode('contradict')}>
              모순 지적
            </button>
          ) : (
            <>
              <button className="btn" disabled={busy} onClick={() => setMode('analyze')}>
                감정 의뢰
              </button>
              <button className="btn" disabled={busy} onClick={props.onAdvise}>
                조언 구하기
              </button>
            </>
          )}
        </div>
      )}
      {mode === 'about' && <AboutForm {...props} onBack={back} />}
      {mode === 'chat' && <ChatForm {...props} onBack={back} />}
      {mode === 'contradict' && <ContradictForm {...props} onBack={back} />}
      {mode === 'analyze' && <AnalyzeForm {...props} onBack={back} />}
    </section>
  )
}

type FormProps = Props & { onBack: () => void }

function BackButton({ onBack, busy }: { onBack: () => void; busy: boolean }) {
  return (
    <button className="btn" disabled={busy} onClick={onBack}>
      뒤로
    </button>
  )
}

function AboutForm({ person, notes, busy, onAskAbout, onBack }: FormProps) {
  const [clueId, setClueId] = useState('')
  return (
    <div className="inline-form">
      <CluePicker
        id={`about-${person.npcId}`}
        label="보여 줄 단서"
        notes={notes}
        value={clueId}
        onChange={setClueId}
        disabled={busy}
      />
      <button className="btn primary" disabled={busy || !clueId} onClick={() => onAskAbout(clueId)}>
        보여 주며 묻기
      </button>
      <BackButton onBack={onBack} busy={busy} />
    </div>
  )
}

function ChatForm({ person, busy, onChat, onBack }: FormProps) {
  const [message, setMessage] = useState('')
  const [waiting, setWaiting] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const text = message.trim()
    if (!text) return
    setWaiting(true)
    const ok = await onChat(text)
    setWaiting(false)
    if (ok) setMessage('')
  }

  return (
    <form onSubmit={submit}>
      <label className="sr-only" htmlFor={`chat-${person.npcId}`}>
        {person.name}에게 할 질문
      </label>
      <textarea
        id={`chat-${person.npcId}`}
        rows={2}
        maxLength={MAX_MESSAGE}
        value={message}
        disabled={busy}
        autoFocus
        placeholder="예: 22시 40분쯤에는 어디 계셨습니까?"
        onChange={(e) => setMessage(e.target.value)}
      />
      <div className="inline-form">
        <button className="btn primary" type="submit" disabled={busy || !message.trim()}>
          묻기
        </button>
        <BackButton onBack={onBack} busy={busy} />
        {waiting && <span className="muted small">{iGa(person.name)} 대답을 고르는 중…</span>}
      </div>
      <p className="muted small">
        AI가 {eulReul(person.name)} 연기한다. 털어놓은 내용은 수첩에 기록되고, 수첩에 있는 것만 증거로 쓸 수 있다.
      </p>
    </form>
  )
}

function ContradictForm({ person, notes, busy, onContradict, onBack }: FormProps) {
  const [statementId, setStatementId] = useState('')
  const [evidenceId, setEvidenceId] = useState('')
  const statements = notes.filter((n) => n.statement && n.speakerNpcId === person.npcId)
  const chosen = statements.find((s) => s.clueId === statementId && !s.broken)
  // 헛짚은 증거는 목록에서 빠지므로 고른 값도 비운 것으로 본다
  const evidence = chosen && !chosen.missed.includes(evidenceId) ? evidenceId : ''

  if (statements.length === 0) {
    return (
      <div className="inline-form">
        <p className="muted small">아직 {person.name}에게서 들은 증언이 없다. 먼저 물어보자.</p>
        <BackButton onBack={onBack} busy={busy} />
      </div>
    )
  }
  return (
    <>
      <fieldset className="statements">
        <legend className="small">{person.name}의 증언</legend>
        {statements.map((s) => (
          <label key={s.clueId} className="check-row">
            <input
              type="radio"
              name={`statement-${person.npcId}`}
              value={s.clueId}
              checked={statementId === s.clueId}
              disabled={busy || s.broken}
              onChange={() => {
                setStatementId(s.clueId)
                setEvidenceId('')
              }}
            />
            <span>
              {s.title}
              {s.broken && <span className="mark-broken"> · 짚음</span>}
            </span>
          </label>
        ))}
      </fieldset>
      <div className="inline-form">
        <CluePicker
          id={`evidence-${person.npcId}`}
          label="맞지 않는 증거"
          notes={notes}
          value={evidence}
          onChange={setEvidenceId}
          exclude={chosen ? [chosen.clueId, ...chosen.missed] : []}
          disabled={busy || !chosen}
        />
        <button
          className="btn primary"
          disabled={busy || !chosen || !evidence}
          onClick={() => onContradict(statementId, evidence)}
        >
          지적하기
        </button>
        <BackButton onBack={onBack} busy={busy} />
      </div>
      <p className="muted small">틀리면 신뢰도가 1 깎인다. 한 번 헛짚은 증거는 같은 증언에 다시 낼 수 없다.</p>
    </>
  )
}

function AnalyzeForm({ person, notes, busy, onAnalyze, onBack }: FormProps) {
  const [clueId, setClueId] = useState('')
  return (
    <>
      {person.specialty && <p className="small">감정 분야: {person.specialty}</p>}
      <div className="inline-form">
        <CluePicker
          id={`analyze-${person.npcId}`}
          label="건넬 단서"
          notes={notes}
          value={clueId}
          onChange={setClueId}
          disabled={busy}
        />
        <button className="btn primary" disabled={busy || !clueId} onClick={() => onAnalyze(clueId)}>
          감정 맡기기
        </button>
        <BackButton onBack={onBack} busy={busy} />
      </div>
      <p className="muted small">분야가 아닌 것을 건네면 거절할 뿐 벌점은 없다.</p>
    </>
  )
}

import { type FormEvent, useEffect, useRef, useState } from 'react'
import { eulReul, gwaWa, iGa } from '../josa'
import type { Note, Person, Topic } from '../types'
import { CluePicker } from './CluePicker'

interface Props {
  person: Person
  notes: Note[]
  aiEnabled: boolean
  busy: boolean
  onAsk: (topic: Topic) => void
  onAskAbout: (clueId: string) => void
  onChat: (message: string) => Promise<boolean>
  onContradict: (statementId: string, evidenceId: string) => void
  onAnalyze: (clueId: string) => void
  onAdvise: () => void
}

const MAX_MESSAGE = 300

/** 인물 한 명과의 대화: 주제 질문, 단서로 묻기, 자유 질문, 모순 지적(용의자) 또는 감정 의뢰(수사관). */
export function PersonPanel(props: Props) {
  const { person, notes, aiEnabled, busy, onAsk, onAskAbout, onChat, onContradict, onAnalyze, onAdvise } = props
  const [aboutId, setAboutId] = useState('')
  const [message, setMessage] = useState('')
  const [waiting, setWaiting] = useState(false)
  const [statementId, setStatementId] = useState('')
  const [evidenceId, setEvidenceId] = useState('')
  const [analyzeId, setAnalyzeId] = useState('')
  const talkRef = useRef<HTMLOListElement>(null)

  const titleOf = (id: string) => notes.find((n) => n.clueId === id)?.title ?? id
  const statements = notes.filter((n) => n.statement && n.speakerNpcId === person.npcId)
  const chosen = statements.find((s) => s.clueId === statementId && !s.broken)
  // 헛짚은 증거는 목록에서 빠지므로 고른 값도 비운 것으로 본다
  const evidence = chosen && !chosen.missed.includes(evidenceId) ? evidenceId : ''

  useEffect(() => {
    const el = talkRef.current
    if (el) el.scrollTop = el.scrollHeight
  }, [person.lines.length])

  async function submitChat(e: FormEvent) {
    e.preventDefault()
    const text = message.trim()
    if (!text) return
    setWaiting(true)
    const ok = await onChat(text)
    setWaiting(false)
    if (ok) setMessage('')
  }

  return (
    <>
      <h2>{person.name}</h2>
      <p className="muted small">
        {person.cleared ? '혐의 풀림' : person.title} · {person.roomName}
      </p>
      <p>{person.description}</p>
      {person.specialty && <p className="small">감정 분야: {person.specialty}</p>}

      {person.lines.length > 0 && (
        <ol className="talk" ref={talkRef} aria-label={`${gwaWa(person.name)} 나눈 대화`}>
          {person.lines.map((l, i) => (
            <li key={i} className={l.detective ? 'line me' : 'line'}>
              <span className="who">{l.detective ? '나' : person.name}</span>
              {l.mark === 'BROKEN' && <span className="mark-broken">모순을 짚었다</span>}
              {l.mark === 'MISS' && <span className="mark-miss">헛짚었다 · 신뢰도 -1</span>}
              <p className="log-text">{l.text}</p>
              {l.revealed.length > 0 && (
                <p className="note-meta">수첩에 기록: {l.revealed.map(titleOf).join(', ')}</p>
              )}
            </li>
          ))}
        </ol>
      )}

      <section className="panel-part">
        <h3>묻기</h3>
        <div className="topics">
          {person.topics.map((t) => (
            <button key={t.topic} className="btn" disabled={busy} onClick={() => onAsk(t.topic)}>
              {t.label}
              {t.progress === 'NEW_LEAD' && <span className="status-new"> · 새로 물을 것</span>}
            </button>
          ))}
          {!person.suspect && (
            <button className="btn" disabled={busy} onClick={onAdvise}>
              조언 구하기
            </button>
          )}
        </div>
        {!person.suspect && (
          <p className="muted small">조언은 공짜다. 정답 대신 다음에 볼 사람이나 장소를 짚어 준다.</p>
        )}
        <div className="inline-form">
          <CluePicker
            id={`about-${person.npcId}`}
            label="수첩의 단서를 보여 주며 묻기"
            notes={notes}
            value={aboutId}
            onChange={setAboutId}
            disabled={busy}
          />
          <button className="btn" disabled={busy || !aboutId} onClick={() => onAskAbout(aboutId)}>
            묻기
          </button>
        </div>
      </section>

      <section className="panel-part">
        <h3>직접 묻기</h3>
        {aiEnabled ? (
          <form onSubmit={submitChat}>
            <label className="sr-only" htmlFor={`chat-${person.npcId}`}>
              {person.name}에게 할 질문
            </label>
            <textarea
              id={`chat-${person.npcId}`}
              rows={2}
              maxLength={MAX_MESSAGE}
              value={message}
              disabled={busy}
              placeholder="예: 22시 40분쯤에는 어디 계셨습니까?"
              onChange={(e) => setMessage(e.target.value)}
            />
            <div className="inline-form">
              <button className="btn" type="submit" disabled={busy || !message.trim()}>
                묻기
              </button>
              {waiting && <span className="muted small">{iGa(person.name)} 대답을 고르는 중…</span>}
            </div>
            <p className="muted small">
              AI가 {eulReul(person.name)} 연기한다. 대화 중 털어놓은 내용은 수첩에 기록되고, 수첩에 있는 것만 증거로 쓸 수
              있다.
            </p>
          </form>
        ) : (
          <p className="muted small">서버에 AI 키가 없어 문장으로 묻기는 꺼져 있다. 위의 질문 버튼은 그대로 쓸 수 있다.</p>
        )}
      </section>

      {person.suspect ? (
        <section className="panel-part">
          <h3>모순 지적</h3>
          {statements.length === 0 ? (
            <p className="muted small">아직 {person.name}에게서 들은 증언이 없다. 먼저 물어보자.</p>
          ) : (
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
                  className="btn"
                  disabled={busy || !chosen || !evidence}
                  onClick={() => onContradict(statementId, evidence)}
                >
                  지적하기
                </button>
              </div>
              <p className="muted small">틀리면 신뢰도가 1 깎인다. 한 번 헛짚은 증거는 같은 증언에 다시 낼 수 없다.</p>
            </>
          )}
        </section>
      ) : (
        <section className="panel-part">
          <h3>감정 의뢰</h3>
          <div className="inline-form">
            <CluePicker
              id={`analyze-${person.npcId}`}
              label="건넬 단서"
              notes={notes}
              value={analyzeId}
              onChange={setAnalyzeId}
              disabled={busy}
            />
            <button className="btn" disabled={busy || !analyzeId} onClick={() => onAnalyze(analyzeId)}>
              감정 맡기기
            </button>
          </div>
          <p className="muted small">분야가 아닌 것을 건네면 거절할 뿐 벌점은 없다.</p>
        </section>
      )}
    </>
  )
}

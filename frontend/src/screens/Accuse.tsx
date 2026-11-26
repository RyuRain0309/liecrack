import { useEffect, useRef, useState } from 'react'
import { CluePicker } from '../components/CluePicker'
import { Face } from '../components/Face'
import { Notebook } from '../components/Notebook'
import type { ConfrontView, GameView, Note } from '../types'
import { personSprite } from '../world/look'

interface Props {
  view: GameView
  busy: boolean
  onAccuse: (culprit: string) => void
  onRebut: (evidenceId: string) => void
  onCancel: () => void
}

/**
 * 범인 지목: 범인을 고르고, 맞으면 최후의 반론을 증거로 하나씩 깬다.
 * PC에서는 오른쪽에 수첩을 펴 두어 단서 본문을 읽으며 고른다(한 화면, 수첩만 안에서 스크롤).
 */
export function Accuse({ view, busy, onAccuse, onRebut, onCancel }: Props) {
  const a = view.accusation!
  // 대결 화면 데이터에는 이름만 있어 용의자 목록에서 얼굴을 찾는다
  const accusedId = a.confront && a.suspects.find((s) => s.name === a.confront?.accusedName)?.id
  return (
    <main className="page accuse">
      <div className="accuse-main">
        {a.confront ? (
          <Confront
            confront={a.confront}
            sprite={accusedId ? personSprite(accusedId) : null}
            notes={view.notebook}
            busy={busy}
            onRebut={onRebut}
          />
        ) : (
          <PickCulprit view={view} busy={busy} onAccuse={onAccuse} onCancel={onCancel} />
        )}
      </div>
      <aside className="window notebook-panel" aria-labelledby="notebook-panel-title">
        <h2 id="notebook-panel-title" className="window-label">
          수첩 {view.notebook.length}
        </h2>
        <Notebook notes={view.notebook} />
      </aside>
    </main>
  )
}

function PickCulprit({ view, busy, onAccuse, onCancel }: Omit<Props, 'onRebut'>) {
  const a = view.accusation!
  const [culprit, setCulprit] = useState('')
  return (
    <>
      <h1>범인 지목</h1>
      <p className="lead">범인을 고른다. 지목당한 사람은 마지막까지 반론을 늘어놓는다.</p>
      <p className="muted small">
        엉뚱한 사람을 고르면 그대로 끝난다. 범인을 고르면 되돌릴 수 없고, 반론마다 수첩의 증거로 받아쳐야 한다. 틀린 증거를
        내밀면 신뢰도가 1 깎인다.
      </p>

      <fieldset>
        <legend>범인</legend>
        {a.suspects.map((s) => (
          <label key={s.id} className={s.cleared ? 'check-row suspect-pick cleared' : 'check-row suspect-pick'}>
            <input
              type="radio"
              name="culprit"
              value={s.id}
              checked={culprit === s.id}
              disabled={busy}
              onChange={() => setCulprit(s.id)}
            />
            <Face sprite={personSprite(s.id)} small />
            <span className={s.cleared ? 'muted' : undefined}>
              {s.name}
              {s.cleared && ' · 혐의 풀림'}
            </span>
          </label>
        ))}
      </fieldset>

      <div className="end-turn">
        <button className="btn primary" disabled={busy || !culprit} onClick={() => onAccuse(culprit)}>
          지목하기
        </button>
        <button className="btn" disabled={busy} onClick={onCancel}>
          조사로 돌아가기
        </button>
      </div>
    </>
  )
}

interface ConfrontProps {
  confront: ConfrontView
  /** 지목한 사람의 스프라이트(찾지 못하면 null) */
  sprite: string | null
  notes: Note[]
  busy: boolean
  onRebut: (evidenceId: string) => void
}

function Confront({ confront: c, sprite, notes, busy, onRebut }: ConfrontProps) {
  const [evidenceId, setEvidenceId] = useState('')
  const evidence = c.missed.includes(evidenceId) ? '' : evidenceId
  const talkRef = useRef<HTMLOListElement>(null)

  useEffect(() => {
    const el = talkRef.current
    if (el) el.scrollTop = el.scrollHeight
  }, [c.lines.length])

  return (
    <>
      <header className="face-head">
        {sprite && <Face sprite={sprite} />}
        <div>
          <h1>최후의 반론</h1>
          <p className="lead">
            {c.accusedName}의 반론 {c.number}/{c.total} · {c.label}
          </p>
        </div>
      </header>

      <ol className="talk confront" ref={talkRef} aria-label="대결에서 주고받은 말">
        {c.lines.map((l, i) => (
          <li key={i} className={l.detective ? 'line me' : 'line'}>
            <span className="who">{l.detective ? '나' : c.accusedName}</span>
            {l.mark === 'BROKEN' && <span className="mark-broken">반론을 깼다</span>}
            {l.mark === 'MISS' && <span className="mark-miss">헛짚었다 · 신뢰도 -1</span>}
            <p className="log-text">{l.text}</p>
          </li>
        ))}
      </ol>

      <div className="inline-form">
        <CluePicker
          id="rebut-evidence"
          label="반론을 깨는 증거"
          notes={notes}
          value={evidence}
          onChange={setEvidenceId}
          exclude={c.missed}
          disabled={busy}
        />
        <button
          className="btn primary"
          disabled={busy || !evidence}
          onClick={() => {
            onRebut(evidence)
            setEvidenceId('')
          }}
        >
          증거 제시
        </button>
      </div>
      <p className="muted small">틀린 증거는 신뢰도를 1 깎는다. 한 번 헛짚은 증거는 같은 반론에 다시 낼 수 없다.</p>
    </>
  )
}

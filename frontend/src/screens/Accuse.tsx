import { useEffect, useRef, useState } from 'react'
import { ClueCard, CluePickerPanel } from '../components/ClueCard'
import { Face } from '../components/Face'
import { Notebook } from '../components/Notebook'
import type { ConfrontView, GameView, Note } from '../types'
import { personSprite } from '../world/look'

interface Props {
  view: GameView
  busy: boolean
  onAccuse: (culprit: string) => void
  onRebut: (evidenceId: string) => void
  onRetreat: () => void
  onCancel: () => void
}

/**
 * 범인 지목: 범인을 고르고, 맞으면 최후의 반론을 증거로 하나씩 깬다.
 * PC에서는 오른쪽에 수첩을 펴 두어 단서 본문을 읽으며 고른다(한 화면, 수첩만 안에서 스크롤).
 */
export function Accuse({ view, busy, onAccuse, onRebut, onRetreat, onCancel }: Props) {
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
            victimPointId={view.caseInfo.victimPointId}
            credibility={view.credibility}
            busy={busy}
            onRebut={onRebut}
            onRetreat={onRetreat}
          />
        ) : (
          <PickCulprit view={view} busy={busy} onAccuse={onAccuse} onCancel={onCancel} />
        )}
      </div>
      <aside className="window notebook-panel" aria-labelledby="notebook-panel-title">
        <h2 id="notebook-panel-title" className="window-label">
          수첩 {view.notebook.length}
        </h2>
        <Notebook caseInfo={view.caseInfo} people={view.people} notes={view.notebook} />
      </aside>
    </main>
  )
}

function PickCulprit({ view, busy, onAccuse, onCancel }: Omit<Props, 'onRebut' | 'onRetreat'>) {
  const a = view.accusation!
  const [culprit, setCulprit] = useState('')
  // 말을 나눈 적 없는 용의자는 얼굴만 알고 이름은 모른다
  const metIds = new Set(view.people.filter((p) => p.met).map((p) => p.npcId))
  return (
    <>
      <h1>범인 지목</h1>
      <p className="lead">범인을 고른다. 지목당한 사람은 마지막까지 반론을 늘어놓는다.</p>
      <p className="muted small">
        엉뚱한 사람을 고르면 그대로 끝난다. 범인을 맞히면 반론마다 수첩의 증거로 받아쳐야 하고, 틀린 증거를 내밀면 신뢰도가 1
        깎인다. 증거가 모자라면 신뢰도 1을 내고 물러나 더 조사할 수 있다.
      </p>
      {view.notebook.length === 0 && (
        <p className="warning">
          <strong>수첩이 비어 있다.</strong> 범인을 맞혀도 반론을 깰 증거가 없다. 먼저 조사하고 오자.
        </p>
      )}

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
            <Face sprite={personSprite(s.id)} size="small" />
            <span className={s.cleared || !metIds.has(s.id) ? 'muted' : undefined}>
              {metIds.has(s.id) ? s.name : '처음 보는 사람'}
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
  victimPointId: string
  credibility: number
  busy: boolean
  onRebut: (evidenceId: string) => void
  onRetreat: () => void
}

function Confront({ confront: c, sprite, notes, victimPointId, credibility, busy, onRebut, onRetreat }: ConfrontProps) {
  const [evidenceId, setEvidenceId] = useState('')
  const [picking, setPicking] = useState(false)
  const evidence = c.missed.includes(evidenceId) ? '' : evidenceId
  const chosen = evidence ? notes.find((n) => n.clueId === evidence) : undefined
  // 수첩이 비었거나 남은 증거를 모두 헛짚었으면 물러나는 것 말고는 할 수 있는 게 없다
  const usable = notes.filter((n) => !c.missed.includes(n.clueId)).length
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

      {/* 반론을 깨는 증거: 수첩 카드에서 고르고, 고른 카드를 보며 내민다 */}
      <div className="rebut">
        {chosen ? (
          <ClueCard note={chosen} victimPointId={victimPointId} />
        ) : (
          <p className="muted small">반론을 깨는 증거를 수첩에서 고른다.</p>
        )}
        <div className="inline-form">
          <button className="btn" disabled={busy || usable === 0} onClick={() => setPicking(true)}>
            {chosen ? '다른 증거 고르기' : '증거 고르기'}
          </button>
          <button
            className="btn primary"
            disabled={busy || !chosen}
            onClick={() => {
              onRebut(evidence)
              setEvidenceId('')
            }}
          >
            증거 제시
          </button>
        </div>
      </div>
      {picking && (
        <div className="picker-modal" role="dialog" aria-modal="true" aria-label="반론을 깨는 증거 고르기">
          <CluePickerPanel
            title="반론을 깨는 증거 고르기"
            note={`${c.accusedName}의 반론 ${c.number}/${c.total} · ${c.label}`}
            notes={notes}
            exclude={c.missed}
            victimPointId={victimPointId}
            onPick={(id) => {
              setEvidenceId(id)
              setPicking(false)
            }}
            onCancel={() => setPicking(false)}
          />
        </div>
      )}
      {usable === 0 ? (
        <p className="warning">
          <strong>낼 증거가 남지 않았다.</strong> 아래에서 물러나 더 조사하고 오자.
        </p>
      ) : (
        <p className="muted small">틀린 증거는 신뢰도를 1 깎는다. 한 번 헛짚은 증거는 같은 반론에 다시 낼 수 없다.</p>
      )}

      <div className="retreat">
        <button className="btn" disabled={busy} onClick={onRetreat}>
          물러나서 더 조사하기 · 신뢰도 -1
        </button>
        <p className="muted small">
          {credibility <= 1
            ? '마지막 신뢰도다. 물러나면 수사에서 빠진다.'
            : '깬 반론은 그대로 남는다. 다시 지목하러 오면 지금 반론부터 이어 간다.'}
        </p>
      </div>
    </>
  )
}

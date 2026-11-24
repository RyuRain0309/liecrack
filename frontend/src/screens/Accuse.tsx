import { useState } from 'react'
import { CluePicker } from '../components/CluePicker'
import { eulReul } from '../josa'
import type { GameView, ProofSlot } from '../types'

interface Props {
  view: GameView
  busy: boolean
  onAccuse: (culprit: string, opportunity: string, means: string, motive: string) => void
  onCancel: () => void
}

const SLOT_HELP: Record<ProofSlot, string> = {
  OPPORTUNITY: '범행 시각에 그 자리에 있었다는 것',
  MEANS: '어떻게 저질렀는지',
  MOTIVE: '왜 저질렀는지',
}

/** 최종 추궁: 범인을 고르고 기회·수단·동기를 수첩의 단서로 입증한다. */
export function Accuse({ view, busy, onAccuse, onCancel }: Props) {
  const a = view.accusation!
  const [culprit, setCulprit] = useState('')
  const [proof, setProof] = useState<Record<ProofSlot, string>>({ OPPORTUNITY: '', MEANS: '', MOTIVE: '' })
  const ready = culprit && proof.OPPORTUNITY && proof.MEANS && proof.MOTIVE
  const wrongLabels = a.slots.filter((s) => a.lastWrongSlots.includes(s.slot)).map((s) => s.label)

  return (
    <main className="page narrow">
      <h1>범인 지목</h1>
      <p className="lead">범인을 고르고 기회, 수단, 동기를 수첩의 단서로 하나씩 입증한다.</p>
      <p className="muted small">
        범인을 잘못 고르면 그대로 끝난다. 범인은 맞았는데 증거가 틀리면 신뢰도가 1 깎이고 다시 낼 수 있다.
      </p>
      {wrongLabels.length > 0 && (
        <p className="wrong" role="status">
          {wrongLabels.join(', ')} 칸의 증거로는 입증되지 않았다.
        </p>
      )}

      <fieldset>
        <legend>범인</legend>
        {a.suspects.map((s) => (
          <label key={s.id} className="check-row">
            <input
              type="radio"
              name="culprit"
              value={s.id}
              checked={culprit === s.id}
              disabled={busy}
              onChange={() => setCulprit(s.id)}
            />
            <span className={s.cleared ? 'muted' : undefined}>
              {s.name}
              {s.cleared && ' · 혐의 풀림'}
            </span>
          </label>
        ))}
      </fieldset>

      {a.slots.map((s) => (
        <fieldset key={s.slot}>
          <legend>{s.label}</legend>
          <p className="muted small">{SLOT_HELP[s.slot]}</p>
          <CluePicker
            id={`slot-${s.slot}`}
            label={`${eulReul(s.label)} 보여 주는 단서`}
            notes={view.notebook}
            value={proof[s.slot]}
            onChange={(id) => setProof({ ...proof, [s.slot]: id })}
            disabled={busy}
          />
        </fieldset>
      ))}

      <div className="end-turn">
        <button
          className="btn primary"
          disabled={busy || !ready}
          onClick={() => onAccuse(culprit, proof.OPPORTUNITY, proof.MEANS, proof.MOTIVE)}
        >
          추궁하기
        </button>
        <button className="btn" disabled={busy} onClick={onCancel}>
          조사로 돌아가기
        </button>
      </div>
    </main>
  )
}

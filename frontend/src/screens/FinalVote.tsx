import { useState } from 'react'
import { Notebook } from '../components/Notebook'
import { SharedClues } from '../components/SharedClues'
import type { GameView, Option } from '../types'

interface Props {
  view: GameView
  busy: boolean
  onAccuse: (culprit: string, motive: string, method: string, insider: string) => void
}

export function FinalVote({ view, busy, onAccuse }: Props) {
  const options = view.voteOptions!
  const [culprit, setCulprit] = useState('')
  const [motive, setMotive] = useState('')
  const [method, setMethod] = useState('')
  const [insider, setInsider] = useState('')
  const ready = culprit && motive && method && insider

  return (
    <main className="page">
      <div className="columns">
        <section>
          <h1>최종 지목</h1>
          <p className="lead">
            범인을 맞히면 수사팀이 이긴다. 동기, 수법, 내부자는 맞힐 때마다 보너스다.
          </p>
          <Choices legend="범인" name="culprit" options={options.suspects} value={culprit} onChange={setCulprit} />
          <Choices legend="동기" name="motive" options={options.motives} value={motive} onChange={setMotive} />
          <Choices legend="수법" name="method" options={options.methods} value={method} onChange={setMethod} />
          <Choices
            legend="매수된 내부자"
            name="insider"
            options={options.insiderCandidates}
            value={insider}
            onChange={setInsider}
          />
          <div className="end-turn">
            <button
              className="btn primary"
              disabled={busy || !ready}
              onClick={() => onAccuse(culprit, motive, method, insider)}
            >
              지목하기
            </button>
            {!ready && <span className="muted small">넷 다 골라야 한다.</span>}
          </div>
        </section>
        <aside className="side">
          <h2>내가 찾은 단서</h2>
          <Notebook notes={view.notebook} />
          <h2>공유된 단서</h2>
          <SharedClues reports={view.reports} />
        </aside>
      </div>
    </main>
  )
}

interface ChoicesProps {
  legend: string
  name: string
  options: Option[]
  value: string
  onChange: (id: string) => void
}

function Choices({ legend, name, options, value, onChange }: ChoicesProps) {
  return (
    <fieldset>
      <legend>{legend}</legend>
      {options.map((o) => (
        <label key={o.id} className="check-row">
          <input type="radio" name={name} checked={value === o.id} onChange={() => onChange(o.id)} />
          <span>{o.text}</span>
        </label>
      ))}
    </fieldset>
  )
}

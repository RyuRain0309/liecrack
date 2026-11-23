import { useState } from 'react'
import { Notebook } from '../components/Notebook'
import type { GameView, Option } from '../types'

interface Props {
  view: GameView
  busy: boolean
  onAccuse: (culprit: string, motive: string, method: string) => void
}

export function FinalVote({ view, busy, onAccuse }: Props) {
  const options = view.voteOptions!
  const [culprit, setCulprit] = useState('')
  const [motive, setMotive] = useState('')
  const [method, setMethod] = useState('')
  const ready = culprit && motive && method

  return (
    <main className="page">
      <div className="columns">
        <section>
          <h1>최종 지목</h1>
          <p className="lead">
            모두 함께 의논해서 하나를 고른다. 범인을 맞히면 수사팀이 이기고, 동기와 수법은 맞힐 때마다 보너스다.
          </p>
          <Choices legend="범인" name="culprit" options={options.suspects} value={culprit} onChange={setCulprit} />
          <Choices legend="동기" name="motive" options={options.motives} value={motive} onChange={setMotive} />
          <Choices legend="수법" name="method" options={options.methods} value={method} onChange={setMethod} />
          <div className="end-turn">
            <button className="btn primary" disabled={busy || !ready} onClick={() => onAccuse(culprit, motive, method)}>
              지목하기
            </button>
            {!ready && <span className="muted small">셋 다 골라야 한다.</span>}
          </div>
        </section>
        <aside className="side">
          <h2>공유된 단서</h2>
          <Notebook notes={view.notebook} split={false} />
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

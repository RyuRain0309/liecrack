import { useState } from 'react'
import { Notebook } from '../components/Notebook'
import type { GameView } from '../types'

interface Props {
  view: GameView
  busy: boolean
  onSubmit: (clueIds: string[]) => void
}

export function ReportScreen({ view, busy, onSubmit }: Props) {
  const candidates = view.reportCandidates
  const [chosen, setChosen] = useState<Set<string>>(() => new Set(candidates.map((c) => c.clueId)))

  const toggle = (id: string) =>
    setChosen((prev) => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })

  return (
    <main className="page">
      <header className="turnbar">
        <p className="muted">
          라운드 {view.round}/{view.rounds} · 리포트
        </p>
      </header>
      <div className="columns">
        <section>
          <h1>{view.player.jobName}의 리포트</h1>
          <p className="lead">
            공유할 단서를 고른다. 봇들의 리포트와 함께 한꺼번에 공개되고, 공유한 단서는 다른 수사관이 이어서 조사할
            실마리가 된다.
          </p>
          {candidates.length === 0 ? (
            <p className="muted">공유할 새 단서가 없다.</p>
          ) : (
            <ul className="rows">
              {candidates.map((c) => (
                <li key={c.clueId}>
                  <label className="check-row">
                    <input type="checkbox" checked={chosen.has(c.clueId)} onChange={() => toggle(c.clueId)} />
                    <span>
                      {c.text}
                      <span className="note-meta">
                        {c.source} · {c.round}라운드
                      </span>
                    </span>
                  </label>
                </li>
              ))}
            </ul>
          )}
          <div className="end-turn">
            <button
              className="btn primary"
              disabled={busy}
              onClick={() => onSubmit(candidates.filter((c) => chosen.has(c.clueId)).map((c) => c.clueId))}
            >
              {chosen.size === 0 ? '아무것도 공유하지 않고 제출' : `단서 ${chosen.size}개 공유하고 제출`}
            </button>
          </div>
        </section>
        <aside className="side">
          <h2>내가 찾은 단서</h2>
          <Notebook notes={view.notebook} />
        </aside>
      </div>
    </main>
  )
}

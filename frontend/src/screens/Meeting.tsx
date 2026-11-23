import { Notebook } from '../components/Notebook'
import { SharedClues } from '../components/SharedClues'
import type { GameView } from '../types'

interface Props {
  view: GameView
  busy: boolean
  onChallenge: (entryId: number) => void
  onProceed: () => void
}

/** 회의: 이번 라운드 리포트를 보고, 수상한 보고에 이의를 제기한다. */
export function Meeting({ view, busy, onChallenge, onProceed }: Props) {
  const thisRound = view.reports.filter((r) => r.round === view.round)
  const earlier = view.reports.filter((r) => r.round < view.round)
  const verdicts = view.log.filter((l) => !l.mine && l.round === view.round && l.text.startsWith('이의 제기'))
  const last = view.round === view.rounds

  return (
    <main className="page">
      <header className="turnbar">
        <p className="muted">
          라운드 {view.round}/{view.rounds} · 회의
        </p>
        <p className="ap">
          남은 이의 제기 <strong>{view.challengesLeft}</strong>/2
        </p>
        <button className="btn primary" disabled={busy} onClick={onProceed}>
          {last ? '최종 지목으로' : `${view.round + 1}라운드 시작`}
        </button>
      </header>

      <div className="columns">
        <section>
          <h1>라운드 {view.round} 리포트</h1>
          <p className="lead">
            모든 수사관의 리포트가 한꺼번에 공개됐다. 이 중 하나는 내부자의 거짓일 수 있다. 같은 곳을 본 사람끼리 말이
            어긋나거나, 내가 직접 본 것과 다르면 의심해 볼 만하다. 이의를 제기하면 진짜인지 가려지고, 거짓이면 진실이
            공개된다.
          </p>
          {verdicts.length > 0 && (
            <ol className="recent">
              {verdicts.map((v, i) => (
                <li key={i} className="log-text">
                  {v.text}
                </li>
              ))}
            </ol>
          )}
          <SharedClues
            reports={thisRound}
            includeMine
            onChallenge={view.challengesLeft > 0 ? onChallenge : undefined}
            busy={busy}
          />
          {earlier.length > 0 && (
            <details>
              <summary>지난 라운드 리포트</summary>
              <SharedClues
                reports={earlier}
                includeMine
                onChallenge={view.challengesLeft > 0 ? onChallenge : undefined}
                busy={busy}
              />
            </details>
          )}
        </section>
        <aside className="side">
          <h2>내가 찾은 단서</h2>
          <Notebook notes={view.notebook} />
        </aside>
      </div>
    </main>
  )
}

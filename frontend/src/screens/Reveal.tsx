import { ieotda } from '../josa'
import type { GameView, Verdict } from '../types'

interface Props {
  view: GameView
  onNewGame: () => void
}

export function Reveal({ view, onNewGame }: Props) {
  const r = view.reveal!
  return (
    <main className="page narrow">
      <h1>{r.investigatorsWin ? '수사팀 승리' : '범인을 놓쳤다'}</h1>
      <p className="lead">
        범인은 {ieotda(r.culprit.answer)}. 동기와 수법 보너스 {r.bonusCount}/2.
      </p>

      <table className="verdicts">
        <thead>
          <tr>
            <th scope="col"></th>
            <th scope="col">지목</th>
            <th scope="col">정답</th>
            <th scope="col">결과</th>
          </tr>
        </thead>
        <tbody>
          <VerdictRow label="범인" v={r.culprit} />
          <VerdictRow label="동기" v={r.motive} />
          <VerdictRow label="수법" v={r.method} />
        </tbody>
      </table>

      <section>
        <h2>실제로 일어난 일</h2>
        <ol className="timeline">
          {r.timeline.map((t, i) => (
            <li key={i}>
              <span className="time">{t.time}</span>
              <span>
                {t.place && <span className="muted">{t.place} · </span>}
                {t.event}
              </span>
            </li>
          ))}
        </ol>
      </section>

      <section>
        <h2>범인에 닿는 핵심 단서</h2>
        <ul className="notes">
          {r.solution.map((s, i) => (
            <li key={i}>
              <p>{s.text}</p>
              <p className="note-meta">
                {s.source} · {s.sharedRound ? `${s.sharedRound}라운드에 공유` : '끝내 공유되지 않음'}
              </p>
            </li>
          ))}
        </ul>
      </section>

      <button className="btn primary" onClick={onNewGame}>
        새 게임
      </button>
    </main>
  )
}

function VerdictRow({ label, v }: { label: string; v: Verdict }) {
  return (
    <tr>
      <th scope="row">{label}</th>
      <td>{v.chosen}</td>
      <td>{v.answer}</td>
      <td className={v.correct ? '' : 'wrong'}>{v.correct ? '맞음' : '틀림'}</td>
    </tr>
  )
}

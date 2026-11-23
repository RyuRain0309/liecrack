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
        범인은 {ieotda(r.culprit.answer)}. 매수된 내부자는 {ieotda(r.insider.answer)}. 보너스 {r.bonusCount}/
        {r.maxBonus}.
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
          <VerdictRow label="내부자" v={r.insider} />
        </tbody>
      </table>

      <section>
        <h2>내부자의 거짓 보고</h2>
        {r.lies.length === 0 ? (
          <p className="muted">내부자는 이번 판에서 거짓 보고를 하지 않았다.</p>
        ) : (
          <ul className="notes">
            {r.lies.map((l, i) => (
              <li key={i}>
                <p>
                  <span className="muted">보고:</span> {l.claimed}
                </p>
                <p>
                  <span className="muted">진실:</span> {l.truth}
                </p>
                <p className="note-meta">
                  {l.source} · {l.round}라운드 · {l.exposed ? '이의 제기로 밝혀냄' : '끝내 밝혀내지 못함'}
                </p>
              </li>
            ))}
          </ul>
        )}
      </section>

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
                {s.source} · {s.knownRound ? `${s.knownRound}라운드에 알게 됨` : '끝내 알지 못함'}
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

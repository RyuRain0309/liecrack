import { eulReul, ieotda } from '../josa'
import type { Ending, GameView } from '../types'

interface Props {
  view: GameView
  onNewGame: () => void
}

const HEADLINE: Record<Ending, string> = {
  SOLVED: '사건 해결',
  WRONG_CULPRIT: '엉뚱한 사람을 지목했다',
  CREDIBILITY_LOST: '수사에서 빠졌다',
}

export function Reveal({ view, onNewGame }: Props) {
  const r = view.reveal!
  return (
    <main className="page narrow">
      <h1>{HEADLINE[r.ending]}</h1>
      <p className="lead">
        범인은 {ieotda(r.culpritName)}.{' '}
        {r.ending === 'WRONG_CULPRIT' && r.accusedName && `당신은 ${eulReul(r.accusedName)} 지목했다. `}
        {r.ending === 'CREDIBILITY_LOST' && '헛짚기를 거듭해 신뢰를 잃었다. '}
        짚어 낸 모순 {r.brokenCount}/{r.contradictionCount}.
      </p>

      <section>
        <h2>진상</h2>
        <p>{r.explanation}</p>
      </section>

      <section>
        <h2>입증에 쓸 수 있었던 단서</h2>
        <table className="verdicts">
          <tbody>
            {r.proof.map((p) => (
              <tr key={p.label}>
                <th scope="row">{p.label}</th>
                <td>{p.titles.join(' / ')}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      {r.missedLies.length > 0 && (
        <section>
          <h2>짚지 못한 거짓말</h2>
          <ul className="notes">
            {r.missedLies.map((m, i) => (
              <li key={i}>
                <p>{m.statementTitle}</p>
                <p className="note-meta">깰 수 있었던 단서: {m.evidenceTitles.join(', ')}</p>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section>
        <h2>실제로 일어난 일</h2>
        <ol className="timeline">
          {r.timeline.map((t, i) => (
            <li key={i}>
              <span className="time">{t.time}</span>
              <span>
                {t.roomName && <span className="muted">{t.roomName} · </span>}
                {t.event}
              </span>
            </li>
          ))}
        </ol>
      </section>

      <button className="btn primary" onClick={onNewGame}>
        새 사건
      </button>
    </main>
  )
}

import { Face } from '../components/Face'
import { eulReul, ieotda } from '../josa'
import type { Ending, GameView } from '../types'
import { personSprite } from '../world/look'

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
  // 결과 데이터에는 이름만 있어 인물 목록에서 얼굴을 찾는다
  const culprit = view.people.find((p) => p.name === r.culpritName)
  return (
    <main className="page narrow">
      <h1>{HEADLINE[r.ending]}</h1>
      <p className="lead">
        범인은 {ieotda(r.culpritName)}.{' '}
        {r.ending === 'WRONG_CULPRIT' && r.accusedName && `당신은 ${eulReul(r.accusedName)} 지목했다. `}
        {r.ending === 'CREDIBILITY_LOST' && '헛짚기를 거듭해 신뢰를 잃었다. '}
        짚어 낸 모순 {r.brokenCount}/{r.contradictionCount}.
      </p>

      {r.confession && (
        <section>
          <h2>{r.culpritName}의 자백</h2>
          <div className="confession">
            {culprit && <Face sprite={personSprite(culprit.npcId)} />}
            <p className="log-text">{r.confession}</p>
          </div>
        </section>
      )}

      <section>
        <h2>진상</h2>
        <p>{r.explanation}</p>
      </section>

      <section>
        <h2>최후의 반론</h2>
        <ul className="notes">
          {r.rebuttals.map((b, i) => (
            <li key={i}>
              <p>
                <span className="muted">{b.label} · </span>
                {b.claim}
              </p>
              <p className="note-meta">깰 수 있었던 증거: {b.titles.join(', ')}</p>
            </li>
          ))}
        </ul>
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

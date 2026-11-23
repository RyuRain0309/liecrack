import { Notebook } from '../components/Notebook'
import { iGa } from '../josa'
import type { GameView, PointStatus } from '../types'

interface Props {
  view: GameView
  busy: boolean
  onMove: (roomId: string) => void
  onInvestigate: (pointId: string) => void
  onTalk: (npcId: string) => void
  onEndTurn: () => void
}

const STATUS_TEXT: Record<PointStatus, string> = {
  NOT_VISITED: '',
  VISITED: '조사함',
  NEW_LEAD: '새로 볼 것이 있다',
}

export function Investigate({ view, busy, onMove, onInvestigate, onTalk, onEndTurn }: Props) {
  const turn = view.turn!
  const loc = view.location!
  const noAp = turn.ap === 0
  const thisRound = view.log.filter((l) => l.mine && l.round === view.round)
  const latest = thisRound[thisRound.length - 1]
  const earlier = view.log.filter((l) => l !== latest)

  return (
    <main className="page">
      <header className="turnbar">
        <p className="muted">
          라운드 {view.round}/{view.rounds} · {turn.jobName}
        </p>
        <p className="ap" aria-label={`남은 행동 ${turn.ap}`}>
          남은 행동 <strong>{turn.ap}</strong>/{view.apPerRound}
        </p>
      </header>

      <div className="columns">
        <section>
          <h1>{loc.roomName}</h1>
          <p className="lead">{loc.description}</p>

          <h2>조사</h2>
          {loc.points.length === 0 ? (
            <p className="muted">이 방에는 {iGa(turn.jobName)} 조사할 곳이 없다.</p>
          ) : (
            <ul className="rows">
              {loc.points.map((p) => (
                <li key={p.pointId} className="action-row">
                  <div>
                    <strong>{p.name}</strong>
                    <span className={`status ${p.status === 'NEW_LEAD' ? 'status-new' : ''}`}>
                      {STATUS_TEXT[p.status]}
                    </span>
                    <p className="muted small">{p.description}</p>
                  </div>
                  <button className="btn" disabled={busy || noAp} onClick={() => onInvestigate(p.pointId)}>
                    조사
                  </button>
                </li>
              ))}
            </ul>
          )}

          <h2>사람</h2>
          {loc.npcs.length === 0 ? (
            <p className="muted">이 방에는 아무도 없다.</p>
          ) : (
            <ul className="rows">
              {loc.npcs.map((n) => (
                <li key={n.npcId} className="action-row">
                  <div>
                    <strong>{n.name}</strong>
                    <span className={`status ${n.status === 'NEW_LEAD' ? 'status-new' : ''}`}>
                      {n.status === 'VISITED' ? '이야기함' : STATUS_TEXT[n.status]}
                    </span>
                  </div>
                  <button className="btn" disabled={busy || noAp} onClick={() => onTalk(n.npcId)}>
                    대화
                  </button>
                </li>
              ))}
            </ul>
          )}

          <h2>이동</h2>
          <div className="exits">
            {loc.exits.map((e) => (
              <button key={e.roomId} className="btn" disabled={busy || noAp} onClick={() => onMove(e.roomId)}>
                {e.name}
              </button>
            ))}
          </div>

          <div className="end-turn">
            <button className="btn primary" disabled={busy} onClick={onEndTurn}>
              차례 마치기
            </button>
            {turn.ap > 0 && <span className="muted small">남은 행동 {turn.ap}개는 버려진다.</span>}
          </div>
        </section>

        <aside className="side">
          {latest && (
            <section>
              <h2>방금</h2>
              <p className="log-text">{latest.text}</p>
            </section>
          )}
          <section>
            <h2>수첩</h2>
            <Notebook notes={view.notebook} />
          </section>
          <details>
            <summary>지난 기록 {earlier.length}줄</summary>
            <ol className="log">
              {earlier.map((l, i) => (
                <li key={i} className={l.mine ? '' : 'muted'}>
                  <span className="small muted">{l.round}R</span> <span className="log-text">{l.text}</span>
                </li>
              ))}
            </ol>
          </details>
        </aside>
      </div>
    </main>
  )
}

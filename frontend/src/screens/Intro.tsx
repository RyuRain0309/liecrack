import type { GameView } from '../types'

interface Props {
  view: GameView
  busy: boolean
  onStart: () => void
}

export function Intro({ view, busy, onStart }: Props) {
  const c = view.caseInfo
  return (
    <main className="page narrow">
      <h1>{c.title}</h1>
      <p className="lead">{c.intro}</p>

      <section>
        <h2>피해자</h2>
        <p>
          <strong>{c.victim.name}</strong> · {c.victim.description}
        </p>
        <p className="muted small">발견 장소: {c.victim.foundAt}</p>
      </section>

      <section>
        <h2>용의자</h2>
        <ul className="rows">
          {c.suspects.map((s) => (
            <li key={s.npcId}>
              <p>
                <strong>{s.name}</strong> · {s.description}
              </p>
              <p className="muted small">지금 {s.roomName}에 있다.</p>
            </li>
          ))}
        </ul>
      </section>

      <section>
        <h2>수사팀 {c.jobs.length}명</h2>
        <ul className="rows">
          {c.jobs.map((j) => (
            <li key={j.jobId}>
              <strong>{j.name}</strong> · {j.description}
            </li>
          ))}
        </ul>
      </section>

      <section>
        <h2>진행</h2>
        <p>
          {view.rounds}라운드 동안 위 순서대로 한 명씩 조사한다. 라운드마다 모두 {c.startRoomName}에서 행동 포인트{' '}
          {view.apPerRound}개를 들고 출발하고, 이동·조사·대화는 한 번에 1씩 쓴다. 라운드가 끝나면 각자 공유할 단서를 골라
          리포트를 내고, 리포트는 모두 낸 뒤 한꺼번에 공개된다. 다른 사람이 공유한 단서로 새 조사가 열리기도 한다.
        </p>
      </section>

      <button className="btn primary" disabled={busy} onClick={onStart}>
        1라운드 시작
      </button>
    </main>
  )
}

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
              <p>
                <strong>{j.name}</strong> {j.bot ? <span className="muted">· 봇</span> : <strong>· 나</strong>}
              </p>
              <p className="muted small">{j.description}</p>
            </li>
          ))}
        </ul>
      </section>

      <section>
        <h2>진행</h2>
        <p>
          {view.rounds}라운드 동안 조사한다. 라운드마다 모두 {c.startRoomName}에서 행동 {view.apPerRound}번을 들고
          출발한다. 배 안은 자유롭게 오갈 수 있고, 조사와 대화에만 행동을 하나씩 쓴다. 인물에게는 직업마다 다른 질문을 한다.
        </p>
        <p>
          라운드가 끝나면 각자 찾은 단서를 리포트로 공유한다. 봇 가운데 한 명은 범인에게 매수된 내부자라서, 리포트에 거짓
          단서를 섞는다. 회의에서 수상한 보고에 이의를 제기하면 진실이 가려진다. 이의 제기는 게임 전체에서{' '}
          {view.challengesLeft}번뿐이다.
        </p>
        <p>마지막에 범인, 동기, 수법, 그리고 내부자를 지목한다. 범인을 맞히면 승리다.</p>
      </section>

      <button className="btn primary" disabled={busy} onClick={onStart}>
        1라운드 시작
      </button>
    </main>
  )
}

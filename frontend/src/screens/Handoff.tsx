import type { GameView } from '../types'

interface Props {
  view: GameView
  onReady: () => void
}

/** 핫시트: 다음 직업에게 화면을 넘기는 사이 화면. 이전 직업의 정보가 보이지 않게 가린다. */
export function Handoff({ view, onReady }: Props) {
  const turn = view.turn!
  const stage = view.phase === 'REPORT' ? '리포트' : '조사'
  return (
    <main className="page narrow handoff">
      <p className="muted">
        라운드 {view.round}/{view.rounds} · {stage} {turn.turnNumber}/{turn.totalTurns}번째
      </p>
      <h1>{turn.jobName} 차례</h1>
      <p>{turn.jobDescription}</p>
      <p className="muted">다른 사람은 화면에서 눈을 돌려 주세요.</p>
      <button className="btn primary" onClick={onReady} autoFocus>
        시작
      </button>
    </main>
  )
}

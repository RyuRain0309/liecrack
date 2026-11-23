import type { GameView } from '../types'

interface Props {
  view: GameView
  round: number
  onContinue: () => void
}

/** 모든 직업이 리포트를 낸 직후, 그 라운드 리포트를 한꺼번에 보여 준다. 모두가 함께 보는 화면. */
export function ReportReveal({ view, round, onContinue }: Props) {
  const reports = view.reports.filter((r) => r.round === round)
  const total = reports.reduce((n, r) => n + r.clues.length, 0)
  const next = view.phase === 'FINAL_VOTE' ? '최종 지목으로' : `${view.round}라운드 시작`
  return (
    <main className="page narrow">
      <p className="muted">모두 함께 보는 화면</p>
      <h1>라운드 {round} 리포트 공개</h1>
      <p className="lead">공유된 단서 {total}개. 이제 모든 직업이 이 단서들을 안다.</p>
      {reports.map((r) => (
        <section key={r.jobId}>
          <h2>{r.jobName}</h2>
          {r.clues.length === 0 ? (
            <p className="muted">공유한 단서 없음</p>
          ) : (
            <ul className="notes">
              {r.clues.map((c) => (
                <li key={c.clueId}>
                  <p>{c.text}</p>
                  <p className="note-meta">{c.source}</p>
                </li>
              ))}
            </ul>
          )}
        </section>
      ))}
      <button className="btn primary" onClick={onContinue}>
        {next}
      </button>
    </main>
  )
}

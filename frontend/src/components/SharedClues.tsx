import type { ReportView, ReportedClue } from '../types'

interface Props {
  reports: ReportView[]
  /** 내 리포트도 보여 줄지 */
  includeMine?: boolean
  /** 있으면 이의 제기 버튼을 보여 준다 */
  onChallenge?: (entryId: number) => void
  busy?: boolean
}

/** 리포트로 공유된 단서. 직업별로 묶어서 보여 주고, 이의 제기 결과를 함께 표시한다. */
export function SharedClues({ reports, includeMine = false, onChallenge, busy = false }: Props) {
  const shown = reports.filter((r) => includeMine || !r.mine)
  if (shown.length === 0) {
    return <p className="muted">아직 공유된 단서가 없다.</p>
  }
  return (
    <>
      {shown.map((r) => (
        <section key={`${r.round}-${r.jobId}`} className="report">
          <h3>
            {r.jobName}
            {r.mine && ' (나)'} <span className="muted small">· {r.round}라운드</span>
          </h3>
          {r.clues.length === 0 ? (
            <p className="muted small">공유한 단서 없음</p>
          ) : (
            <ul className="notes">
              {r.clues.map((c) => (
                <SharedClue key={c.entryId} clue={c} onChallenge={onChallenge} busy={busy} />
              ))}
            </ul>
          )}
        </section>
      ))}
    </>
  )
}

function SharedClue({
  clue,
  onChallenge,
  busy,
}: {
  clue: ReportedClue
  onChallenge?: (entryId: number) => void
  busy: boolean
}) {
  return (
    <li className="shared-clue">
      <div>
        <p>{clue.text}</p>
        {clue.state === 'EXPOSED' && (
          <p className="note-meta">
            <span className="wrong">거짓으로 밝혀짐.</span> 원래 보고: {clue.retractedText}
          </p>
        )}
        <p className="note-meta">
          {clue.source}
          {clue.state === 'CONFIRMED' && ' · 사실로 확인됨'}
        </p>
      </div>
      {onChallenge && clue.challengeable && (
        <button className="btn" disabled={busy} onClick={() => onChallenge(clue.entryId)}>
          이의 제기
        </button>
      )}
    </li>
  )
}

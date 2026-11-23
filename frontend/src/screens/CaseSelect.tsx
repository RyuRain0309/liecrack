import type { CaseSummary } from '../types'

interface Props {
  cases: CaseSummary[] | null
  busy: boolean
  onStart: (caseId: string) => void
}

export function CaseSelect({ cases, busy, onStart }: Props) {
  return (
    <main className="page narrow">
      <h1>사건 선택</h1>
      <p className="lead">
        한 화면을 돌려 가며 직업마다 차례로 조사한다. 직업마다 볼 수 있는 단서가 다르니, 라운드 끝 리포트로
        무엇을 공유할지가 수사의 핵심이다.
      </p>
      {cases === null && <p className="muted">불러오는 중…</p>}
      {cases?.length === 0 && <p className="muted">등록된 사건이 없다.</p>}
      <ul className="rows">
        {cases?.map((c) => (
          <li key={c.caseId} className="case-row">
            <h2>{c.title}</h2>
            <p>{c.summary}</p>
            <p className="muted small">
              {c.mapName} · {c.playerCount}인 ({c.jobNames.join(', ')}) · {c.rounds}라운드 · 약 {c.estMinutes}분 ·
              난이도 {c.difficulty}/5
            </p>
            <button className="btn primary" disabled={busy} onClick={() => onStart(c.caseId)}>
              이 사건으로 시작
            </button>
          </li>
        ))}
      </ul>
    </main>
  )
}

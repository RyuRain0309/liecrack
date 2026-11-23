import { useState } from 'react'
import type { CaseSummary } from '../types'

interface Props {
  cases: CaseSummary[] | null
  busy: boolean
  onStart: (caseId: string, jobId: string) => void
}

export function CaseSelect({ cases, busy, onStart }: Props) {
  const [picked, setPicked] = useState<string | null>(null)

  return (
    <main className="page narrow">
      <h1>사건 선택</h1>
      <p className="lead">
        직업 하나를 맡아 조사한다. 나머지 수사관은 봇이 맡고, 그중 한 명은 범인에게 매수된 내부자다. 내부자는 리포트에
        거짓을 섞는다.
      </p>
      {cases === null && <p className="muted">불러오는 중…</p>}
      {cases?.length === 0 && <p className="muted">등록된 사건이 없다.</p>}
      <ul className="rows">
        {cases?.map((c) => (
          <li key={c.caseId} className="case-row">
            <h2>{c.title}</h2>
            <p>{c.summary}</p>
            <p className="muted small">
              {c.mapName} · 수사관 {c.playerCount}명 · {c.rounds}라운드 · 약 {c.estMinutes}분 · 난이도 {c.difficulty}/5
            </p>
            {picked === c.caseId ? (
              <fieldset>
                <legend>맡을 직업</legend>
                <ul className="job-pick">
                  {c.jobs.map((j) => (
                    <li key={j.jobId}>
                      <button className="btn" disabled={busy} onClick={() => onStart(c.caseId, j.jobId)}>
                        {j.name}
                      </button>
                      <span className="muted small">{j.description}</span>
                    </li>
                  ))}
                </ul>
              </fieldset>
            ) : (
              <button className="btn primary" onClick={() => setPicked(c.caseId)}>
                이 사건 고르기
              </button>
            )}
          </li>
        ))}
      </ul>
    </main>
  )
}

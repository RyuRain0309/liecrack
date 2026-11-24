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
        배 위에서 일어난 사건을 혼자 맡는다. 승무원들의 도움으로 증거를 모으고, 용의자의 거짓말을 증거로 무너뜨려 범인을
        입증한다.
      </p>
      {cases === null && <p className="muted">불러오는 중…</p>}
      {cases?.length === 0 && <p className="muted">등록된 사건이 없다.</p>}
      <ul className="rows">
        {cases?.map((c) => (
          <li key={c.caseId} className="case-row">
            <h2>{c.title}</h2>
            <p>{c.summary}</p>
            <p className="muted small">
              {c.mapName} · 약 {c.estMinutes}분 · 난이도 {c.difficulty}/5
            </p>
            <button className="btn primary" disabled={busy} onClick={() => onStart(c.caseId)}>
              이 사건 맡기
            </button>
          </li>
        ))}
      </ul>
    </main>
  )
}

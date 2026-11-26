import { Pips } from '../components/Pips'
import { Sprite } from '../components/Sprite'
import type { CaseSummary } from '../types'
import { DETECTIVE_SPRITE } from '../world/look'

interface Props {
  cases: CaseSummary[] | null
  busy: boolean
  onStart: (caseId: string) => void
}

/** 타이틀 화면: 게임 이름(가칭)과 탐정, 그 아래 맡을 수 있는 사건 파일. */
export function CaseSelect({ cases, busy, onStart }: Props) {
  return (
    <main className="page title-page">
      <header className="title-hero">
        <Sprite sprite={DETECTIVE_SPRITE} />
        <div>
          <h1 className="game-title">
            Honest<wbr />
            Investigator
          </h1>
          <p className="lead">
            배 위에서 일어난 사건을 혼자 맡는다. 승무원들의 도움으로 증거를 모으고, 용의자의 거짓말을 증거로 무너뜨려
            범인을 입증한다.
          </p>
        </div>
      </header>

      <section className="window case-files" aria-labelledby="case-files-title">
        <h2 id="case-files-title" className="window-label">
          사건 파일
        </h2>
        {cases === null && <p className="muted">불러오는 중…</p>}
        {cases?.length === 0 && <p className="muted">등록된 사건이 없다.</p>}
        <ul>
          {cases?.map((c) => (
            <li key={c.caseId} className="case-file">
              <h3>{c.title}</h3>
              <p className="case-meta">
                {c.mapName} · 약 {c.estMinutes}분 · 난이도 <Pips value={c.difficulty} max={5} />
                <span className="sr-only">
                  {' '}
                  {c.difficulty}/5
                </span>
              </p>
              <p>{c.summary}</p>
              <button className="btn primary" disabled={busy} onClick={() => onStart(c.caseId)}>
                이 사건 맡기
              </button>
            </li>
          ))}
        </ul>
      </section>
    </main>
  )
}

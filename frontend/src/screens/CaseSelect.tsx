import { useState } from 'react'
import { Pips } from '../components/Pips'
import { Sprite } from '../components/Sprite'
import { HEADLINE } from '../ending'
import type { CaseSummary, GameView } from '../types'
import { DETECTIVE_SPRITE } from '../world/look'

interface Props {
  cases: CaseSummary[] | null
  /** 이 브라우저에서 하던 게임(없으면 null) */
  saved: GameView | null
  busy: boolean
  onContinue: (game: GameView) => void
  onStart: (caseId: string) => void
}

/**
 * 메인 화면: 게임 이름(가칭)과 탐정, 하던 게임이 있으면 "이어하기", 그 아래 맡을 수 있는 사건 파일.
 * 새로고침하거나 나갔다 들어와도 하던 화면으로 바로 가지 않고 여기서 고른다.
 */
export function CaseSelect({ cases, saved, busy, onContinue, onStart }: Props) {
  // 끝나지 않은 게임이 있으면 새로 맡기 전에 한 번 더 묻는다(새로 맡으면 하던 게임은 이어할 수 없다)
  const [confirming, setConfirming] = useState<string | null>(null)
  // 실패한 판도 재도전할 수 있으니 새 사건을 맡기 전에 한 번 더 묻는다
  const unfinished = saved !== null && (saved.phase !== 'REVEAL' || saved.failed)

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

      {saved && <SavedGame game={saved} busy={busy} onContinue={() => onContinue(saved)} />}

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
              {confirming === c.caseId ? (
                <div className="case-confirm">
                  <button className="btn primary" disabled={busy} autoFocus onClick={() => onStart(c.caseId)}>
                    하던 사건을 지우고 맡기
                  </button>
                  <button className="btn" onClick={() => setConfirming(null)}>
                    그만두기
                  </button>
                </div>
              ) : (
                <button
                  className={unfinished ? 'btn' : 'btn primary'}
                  disabled={busy}
                  onClick={() => (unfinished ? setConfirming(c.caseId) : onStart(c.caseId))}
                >
                  이 사건 맡기
                </button>
              )}
            </li>
          ))}
        </ul>
      </section>
    </main>
  )
}

/** 하던 게임이 어디까지 왔는지 */
function progress(g: GameView): string {
  switch (g.phase) {
    case 'CASE_INTRO':
      return '사건 브리핑'
    case 'INVESTIGATE': {
      if (g.confrontPaused) return '최후의 반론에서 물러나 조사 중'
      const room = g.plan?.rooms.find((r) => r.roomId === g.plan?.currentRoomId)
      return room ? `${room.name}에서 조사 중` : '조사 중'
    }
    case 'ACCUSE':
      return '범인 지목'
    case 'CONFRONT':
      return '최후의 반론'
    case 'REVEAL':
      return g.reveal ? HEADLINE[g.reveal.ending] : g.failed ? '신뢰를 잃었다' : '사건 종료'
  }
}

/**
 * 이어하기: 하던 사건의 이름과 진행, 돌아가는 버튼(열자마자 포커스가 있어 Enter·Space로 바로 이어 간다).
 * 끝난 사건이면 결과를 다시 볼 수 있게만 두고, 주 버튼은 사건 파일에 넘긴다.
 */
function SavedGame({ game: g, busy, onContinue }: { game: GameView; busy: boolean; onContinue: () => void }) {
  // 실패한 판은 재도전할 수 있으니 이어하기(실패 화면으로)
  const ended = g.phase === 'REVEAL' && !g.failed
  return (
    <section className="window case-files saved-game" aria-labelledby="saved-game-title">
      <h2 id="saved-game-title" className="window-label">
        {ended ? '마지막으로 맡은 사건' : '하던 사건'}
      </h2>
      <div className="case-file">
        <h3>{g.caseInfo.title}</h3>
        <p className="case-meta">
          {progress(g)} · 단서 {g.notebook.length}개 · 신뢰도 <Pips value={g.credibility} max={g.maxCredibility} />
          <span className="sr-only">
            {' '}
            {g.credibility}/{g.maxCredibility}
          </span>
        </p>
        {ended ? (
          <button className="btn" disabled={busy} onClick={onContinue}>
            결과 다시 보기
          </button>
        ) : (
          <button className="btn primary" disabled={busy} autoFocus onClick={onContinue}>
            이어하기
          </button>
        )}
      </div>
    </section>
  )
}

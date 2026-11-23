import { useCallback, useEffect, useState } from 'react'
import { api, ApiError } from './api'
import { CaseSelect } from './screens/CaseSelect'
import { FinalVote } from './screens/FinalVote'
import { Intro } from './screens/Intro'
import { Investigate } from './screens/Investigate'
import { Meeting } from './screens/Meeting'
import { ReportScreen } from './screens/ReportScreen'
import { Reveal } from './screens/Reveal'
import type { CaseSummary, GameView } from './types'

// 새로고침해도 진행 중인 게임으로 돌아오기 위한 기록(이 브라우저에만 저장)
const STORAGE_KEY = 'honest-investigator.game'

function loadGameId(): string | null {
  try {
    return localStorage.getItem(STORAGE_KEY)
  } catch {
    return null
  }
}

function saveGameId(id: string | null) {
  try {
    if (id) localStorage.setItem(STORAGE_KEY, id)
    else localStorage.removeItem(STORAGE_KEY)
  } catch {
    // 저장소를 못 써도 게임은 계속된다
  }
}

function errorText(e: unknown): string {
  if (e instanceof ApiError) return e.message
  return '서버에 연결할 수 없다.'
}

function App() {
  const [cases, setCases] = useState<CaseSummary[] | null>(null)
  const [view, setView] = useState<GameView | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadCases = useCallback(() => {
    api
      .listCases()
      .then(setCases)
      .catch((e: unknown) => setError(errorText(e)))
  }, [])

  useEffect(() => {
    const gameId = loadGameId()
    if (!gameId) {
      loadCases()
      return
    }
    api
      .getGame(gameId)
      .then(setView)
      .catch(() => {
        // 서버가 재시작되면 게임은 사라진다
        saveGameId(null)
        loadCases()
      })
  }, [loadCases])

  useEffect(() => {
    if (view) saveGameId(view.gameId)
  }, [view])

  // 단계가 바뀌면 새 화면을 맨 위부터 보여 준다
  const phase = view?.phase
  const round = view?.round
  useEffect(() => {
    window.scrollTo(0, 0)
  }, [phase, round])

  async function run(action: () => Promise<GameView>) {
    setBusy(true)
    setError(null)
    try {
      setView(await action())
    } catch (e) {
      setError(errorText(e))
    } finally {
      setBusy(false)
    }
  }

  function newGame() {
    saveGameId(null)
    setView(null)
    setCases(null)
    loadCases()
  }

  const errorLine = error && (
    <p className="error" role="alert">
      <strong>할 수 없다.</strong> {error}
    </p>
  )

  if (!view) {
    return (
      <>
        {errorLine}
        <CaseSelect cases={cases} busy={busy} onStart={(caseId, jobId) => run(() => api.createGame(caseId, jobId))} />
      </>
    )
  }

  const id = view.gameId
  let screen
  switch (view.phase) {
    case 'CASE_INTRO':
      screen = <Intro view={view} busy={busy} onStart={() => run(() => api.start(id))} />
      break
    case 'INVESTIGATE':
      screen = (
        <Investigate
          key={view.round}
          view={view}
          busy={busy}
          onMove={(roomId) => run(() => api.move(id, roomId))}
          onInvestigate={(pointId) => run(() => api.investigate(id, pointId))}
          onTalk={(npcId) => run(() => api.talk(id, npcId))}
          onEndTurn={() => run(() => api.endTurn(id))}
        />
      )
      break
    case 'REPORT':
      screen = (
        <ReportScreen
          key={view.round}
          view={view}
          busy={busy}
          onSubmit={(clueIds) => run(() => api.report(id, clueIds))}
        />
      )
      break
    case 'MEETING':
      screen = (
        <Meeting
          view={view}
          busy={busy}
          onChallenge={(entryId) => run(() => api.challenge(id, entryId))}
          onProceed={() => run(() => api.proceed(id))}
        />
      )
      break
    case 'FINAL_VOTE':
      screen = (
        <FinalVote
          view={view}
          busy={busy}
          onAccuse={(c, m, x, ins) => run(() => api.accuse(id, c, m, x, ins))}
        />
      )
      break
    case 'REVEAL':
      screen = <Reveal view={view} onNewGame={newGame} />
      break
  }

  return (
    <>
      <div className="topbar">
        <span>
          {view.caseInfo.title} · {view.player.jobName}
        </span>
        <button className="link" onClick={newGame}>
          다른 사건
        </button>
      </div>
      {errorLine}
      {screen}
    </>
  )
}

export default App

import { useCallback, useEffect, useState } from 'react'
import { api, ApiError } from './api'
import { CaseSelect } from './screens/CaseSelect'
import { FinalVote } from './screens/FinalVote'
import { Handoff } from './screens/Handoff'
import { Intro } from './screens/Intro'
import { Investigate } from './screens/Investigate'
import { ReportReveal } from './screens/ReportReveal'
import { ReportScreen } from './screens/ReportScreen'
import { Reveal } from './screens/Reveal'
import type { CaseSummary, GameView } from './types'

// 새로고침해도 진행 중인 게임으로 돌아오기 위한 기록(이 브라우저에만 저장)
const STORAGE_KEY = 'honest-investigator.session'

interface Session {
  gameId: string
  /** 화면을 넘겨받았다고 확인한 차례 ("페이즈:라운드:직업") */
  ackTurn: string
  /** 이미 본 리포트 공개 라운드 */
  seenReportRound: number
}

function loadSession(): Session | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? (JSON.parse(raw) as Session) : null
  } catch {
    return null
  }
}

function saveSession(s: Session | null) {
  try {
    if (s) localStorage.setItem(STORAGE_KEY, JSON.stringify(s))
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
  const [ackTurn, setAckTurn] = useState('')
  const [seenReportRound, setSeenReportRound] = useState(0)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadCases = useCallback(() => {
    api
      .listCases()
      .then(setCases)
      .catch((e: unknown) => setError(errorText(e)))
  }, [])

  useEffect(() => {
    const session = loadSession()
    if (!session) {
      loadCases()
      return
    }
    api
      .getGame(session.gameId)
      .then((v) => {
        setAckTurn(session.ackTurn)
        setSeenReportRound(session.seenReportRound)
        setView(v)
      })
      .catch(() => {
        // 서버가 재시작되면 게임은 사라진다
        saveSession(null)
        loadCases()
      })
  }, [loadCases])

  useEffect(() => {
    if (view) saveSession({ gameId: view.gameId, ackTurn, seenReportRound })
  }, [view, ackTurn, seenReportRound])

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
    saveSession(null)
    setView(null)
    setAckTurn('')
    setSeenReportRound(0)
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
        <CaseSelect cases={cases} busy={busy} onStart={(caseId) => run(() => api.createGame(caseId))} />
      </>
    )
  }

  const id = view.gameId
  const latestReportRound = Math.max(0, ...view.reports.map((r) => r.round))
  const turnKey = view.turn ? `${view.phase}:${view.round}:${view.turn.jobId}` : ''

  let screen
  if (latestReportRound > seenReportRound && view.phase !== 'REPORT') {
    screen = (
      <ReportReveal view={view} round={latestReportRound} onContinue={() => setSeenReportRound(latestReportRound)} />
    )
  } else if (view.turn && turnKey !== ackTurn) {
    screen = <Handoff view={view} onReady={() => setAckTurn(turnKey)} />
  } else {
    switch (view.phase) {
      case 'CASE_INTRO':
        screen = <Intro view={view} busy={busy} onStart={() => run(() => api.start(id))} />
        break
      case 'INVESTIGATE':
        screen = (
          <Investigate
            key={turnKey}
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
            key={turnKey}
            view={view}
            busy={busy}
            onSubmit={(clueIds) => run(() => api.report(id, clueIds))}
          />
        )
        break
      case 'FINAL_VOTE':
        screen = (
          <FinalVote view={view} busy={busy} onAccuse={(c, m, x) => run(() => api.accuse(id, c, m, x))} />
        )
        break
      case 'REVEAL':
        screen = <Reveal view={view} onNewGame={newGame} />
        break
    }
  }

  return (
    <>
      <div className="topbar">
        <span>{view.caseInfo.title}</span>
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

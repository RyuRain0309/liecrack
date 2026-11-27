import { useCallback, useEffect, useState } from 'react'
import { api, ApiError } from './api'
import { Credibility } from './components/Credibility'
import { Accuse } from './screens/Accuse'
import { CaseSelect } from './screens/CaseSelect'
import { Intro } from './screens/Intro'
import { Investigate } from './screens/Investigate'
import { Reveal } from './screens/Reveal'
import type { CaseSummary, GameView } from './types'

// 메인 화면의 "이어하기"로 하던 게임에 돌아오기 위한 기록(이 브라우저에만 저장)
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

/** 서버에 그 게임이 없다(서버를 다시 시작하면 게임은 사라진다) */
const gone = (e: unknown) => e instanceof ApiError && e.code === 'NOT_FOUND'

function App() {
  const [cases, setCases] = useState<CaseSummary[] | null>(null)
  /** 메인 화면의 "이어하기"로 돌아갈 게임(없으면 null) */
  const [saved, setSaved] = useState<GameView | null>(null)
  /** 하고 있는 게임. null이면 메인 화면 */
  const [view, setView] = useState<GameView | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadCases = useCallback(() => {
    api
      .listCases()
      .then(setCases)
      .catch((e: unknown) => setError(errorText(e)))
  }, [])

  // 처음 열면(새로고침, 나갔다 들어오기) 하던 화면으로 바로 가지 않고 메인 화면부터 띄운다.
  // 이 브라우저에 남은 게임이 서버에 아직 있으면 "이어하기"로 둔다. 사건 목록과 함께 받아 한 번에 그린다.
  useEffect(() => {
    const gameId = loadGameId()
    const resume = gameId
      ? api.getGame(gameId).catch((e: unknown) => {
          // 서버에 없는 게임만 잊는다. 서버에 닿지 못한 것이면 다음에 다시 찾도록 남겨 둔다
          if (gone(e)) saveGameId(null)
          return null
        })
      : Promise.resolve(null)
    Promise.all([api.listCases(), resume])
      .then(([list, game]) => {
        setSaved(game)
        setCases(list)
      })
      .catch((e: unknown) => setError(errorText(e)))
  }, [])

  useEffect(() => {
    if (view) saveGameId(view.gameId)
  }, [view])

  // 단계가 바뀌면 새 화면을 맨 위부터 보여 준다
  const phase = view?.phase
  useEffect(() => {
    window.scrollTo(0, 0)
  }, [phase])

  /** @returns 성공했는지(실패하면 오류 줄을 띄운다) */
  async function run(action: () => Promise<GameView>): Promise<boolean> {
    setBusy(true)
    setError(null)
    try {
      setView(await action())
      return true
    } catch (e) {
      setError(errorText(e))
      return false
    } finally {
      setBusy(false)
    }
  }

  /** 메인 화면으로. 하던 게임은 그대로 두고 "이어하기"로 돌아온다 */
  function toMainMenu() {
    setSaved(view)
    setView(null)
    setError(null)
    if (!cases) loadCases()
  }

  /** 끝난 게임을 치우고 메인 화면으로(결과 화면의 "새 사건") */
  function newGame() {
    saveGameId(null)
    setSaved(null)
    setView(null)
    setError(null)
    if (!cases) loadCases()
  }

  /** 이어하기: 서버에서 지금 상태를 다시 받아 그 화면으로 간다 */
  function continueGame(game: GameView) {
    setBusy(true)
    setError(null)
    api
      .getGame(game.gameId)
      .then(setView)
      .catch((e: unknown) => {
        if (gone(e)) {
          saveGameId(null)
          setSaved(null)
          setError('서버가 다시 시작되어 이 게임은 사라졌다.')
        } else {
          setError(errorText(e))
        }
      })
      .finally(() => setBusy(false))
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
        <CaseSelect
          cases={cases}
          saved={saved}
          busy={busy}
          onContinue={continueGame}
          onStart={(caseId) => run(() => api.createGame(caseId))}
        />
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
          view={view}
          busy={busy}
          onMove={(roomId) => run(() => api.move(id, roomId))}
          onInvestigate={(pointId) => run(() => api.investigate(id, pointId))}
          onTalk={(req) => run(() => api.talk(id, req))}
          onContradict={(statementId, evidenceId) => run(() => api.contradict(id, statementId, evidenceId))}
          onAccuse={() => run(() => api.beginAccusation(id))}
        />
      )
      break
    case 'ACCUSE':
    case 'CONFRONT':
      screen = (
        <Accuse
          view={view}
          busy={busy}
          onAccuse={(culprit) => run(() => api.accuse(id, culprit))}
          onRebut={(evidenceId) => run(() => api.rebut(id, evidenceId))}
          onRetreat={() => run(() => api.retreat(id))}
          onCancel={() => run(() => api.cancelAccusation(id))}
        />
      )
      break
    case 'REVEAL':
      screen = <Reveal view={view} onNewGame={newGame} />
      break
  }

  return (
    <>
      <div className={view.phase === 'REVEAL' ? 'topbar report-width' : 'topbar'}>
        <span className="topbar-title">{view.caseInfo.title}</span>
        {view.phase !== 'REVEAL' && <Credibility value={view.credibility} max={view.maxCredibility} />}
        <button className="link" disabled={busy} onClick={toMainMenu}>
          메인 화면
        </button>
      </div>
      {errorLine}
      {screen}
    </>
  )
}

export default App

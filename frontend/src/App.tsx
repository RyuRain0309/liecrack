import { useCallback, useEffect, useState } from 'react'
import { api, ApiError } from './api'
import { Credibility } from './components/Credibility'
import { isMuted, play, preloadSounds, setMuted } from './sound'
import { CaseSelect } from './screens/CaseSelect'
import { Failure } from './screens/Failure'
import { Gathering } from './screens/Gathering'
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
  /** 지목·대결 도중 끝난 결과. 로비 장면에서 마무리(자백·빗나간 지목)를 다 보여 준 뒤 결과 화면으로 넘긴다 */
  const [finale, setFinale] = useState<GameView | null>(null)

  const loadCases = useCallback(() => {
    api
      .listCases()
      .then(setCases)
      .catch((e: unknown) => setError(errorText(e)))
  }, [])

  // 효과음: 미리 불러 두고, 단추를 누르면 짧은 클릭(제 소리를 내는 단추는 data-sfx로 뺀다).
  // 누른 단추가 화면에서 바뀌기 전에 보도록 캡처 단계에서 받는다
  useEffect(() => {
    preloadSounds()
    function onClick(e: MouseEvent) {
      const b = (e.target as Element | null)?.closest('button')
      if (b && !b.disabled && !b.hasAttribute('data-sfx')) play('tap')
    }
    document.addEventListener('click', onClick, true)
    return () => document.removeEventListener('click', onClick, true)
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

  /** 범인 지목 장면의 행동: 게임이 끝났으면(REVEAL) 바로 결과로 가지 않고 장면에 마무리를 맡긴다 */
  async function runScene(action: () => Promise<GameView>): Promise<boolean> {
    setBusy(true)
    setError(null)
    try {
      const next = await action()
      if (next.phase === 'REVEAL') setFinale(next)
      else setView(next)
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
    setFinale(null)
    setError(null)
    if (!cases) loadCases()
  }

  /** 끝난 게임을 치우고 메인 화면으로(결과 화면의 "새 사건") */
  function newGame() {
    saveGameId(null)
    setSaved(null)
    setView(null)
    setFinale(null)
    setError(null)
    if (!cases) loadCases()
  }

  /** 이어하기: 서버에서 지금 상태를 다시 받아 그 화면으로 간다 */
  function continueGame(game: GameView) {
    setBusy(true)
    setError(null)
    setFinale(null)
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
        <Gathering
          view={view}
          finale={finale}
          busy={busy}
          onAccuse={(culprit) => runScene(() => api.accuse(id, culprit))}
          onRebut={(evidenceId, message) => runScene(() => api.rebut(id, evidenceId, message))}
          onTalk={(message) => runScene(() => api.confrontTalk(id, message))}
          onRetreat={() => runScene(() => api.retreat(id))}
          onCancel={() => run(() => api.cancelAccusation(id))}
          onFinaleDone={() => {
            if (finale) setView(finale)
            setFinale(null)
          }}
        />
      )
      break
    case 'REVEAL':
      screen = view.failed ? (
        <Failure
          view={view}
          busy={busy}
          onRetry={() => run(() => api.retry(id))}
          onGiveUp={() => run(() => api.giveUp(id))}
        />
      ) : (
        <Reveal view={view} onNewGame={newGame} />
      )
      break
  }

  return (
    <>
      <div className={view.phase === 'REVEAL' ? 'topbar report-width' : 'topbar'}>
        <span className="topbar-title">{view.caseInfo.title}</span>
        {view.phase !== 'REVEAL' && <Credibility value={(finale ?? view).credibility} max={view.maxCredibility} />}
        <SoundToggle />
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

/** 위쪽 줄의 소리 끄기·켜기(브라우저에 기억한다) */
function SoundToggle() {
  const [muted, setMutedState] = useState(isMuted)
  return (
    <button
      className="link"
      data-sfx
      aria-pressed={muted}
      onClick={() => {
        setMuted(!muted)
        setMutedState(!muted)
      }}
    >
      {muted ? '소리 켜기' : '소리 끄기'}
    </button>
  )
}

import { useEffect, useState } from 'react'

type Health = {
  status: string
  maps: number
  cases: number
}

type State =
  | { kind: 'loading' }
  | { kind: 'ok'; health: Health }
  | { kind: 'error'; message: string }

// 1단계: 백엔드 연결 확인용 화면. 실제 게임 화면은 2단계(텍스트 프로토타입)에서 만든다.
function App() {
  const [state, setState] = useState<State>({ kind: 'loading' })

  useEffect(() => {
    fetch('/api/health')
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`)
        return res.json() as Promise<Health>
      })
      .then((health) => setState({ kind: 'ok', health }))
      .catch((e: unknown) => setState({ kind: 'error', message: String(e) }))
  }, [])

  return (
    <main>
      <h1>HonestInvestigator</h1>
      {state.kind === 'loading' && <p className="status">백엔드 확인 중…</p>}
      {state.kind === 'ok' && (
        <p className="status">
          백엔드 {state.health.status} · 맵 {state.health.maps}개 · 사건 {state.health.cases}개
        </p>
      )}
      {state.kind === 'error' && (
        <p className="status error">백엔드에 연결할 수 없음: {state.message}</p>
      )}
    </main>
  )
}

export default App

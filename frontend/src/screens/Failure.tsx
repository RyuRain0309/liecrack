import { useEffect, useRef } from 'react'
import { Sprite } from '../components/Sprite'
import { play } from '../sound'
import type { GameView } from '../types'
import { DETECTIVE_SPRITE } from '../world/look'

interface Props {
  view: GameView
  busy: boolean
  onRetry: () => void
  onGiveUp: () => void
}

/**
 * 실패 엔딩: 진상 대신 "신뢰를 잃었다"만 보여 준다(지목이 틀렸는지도 말하지 않는다).
 * 재도전은 조사로 돌아가 다시 한다(모은 단서는 그대로, 신뢰도는 다시 채우고 최후의 반론은 처음부터).
 * 진상 보기를 고르면 결과 화면으로 가고 그 판은 끝난다. 메인 화면은 위쪽 줄에 있다.
 */
export function Failure({ view, busy, onRetry, onGiveUp }: Props) {
  const retryRef = useRef<HTMLButtonElement>(null)
  // Space·Enter로 바로 재도전할 수 있게
  useEffect(() => {
    retryRef.current?.focus()
    play('fail')
  }, [])

  return (
    <main className="page failure">
      <Sprite sprite={DETECTIVE_SPRITE} />
      <p className="failure-case">{view.caseInfo.title}</p>
      <h1>신뢰를 잃었다</h1>
      <p className="lead">더는 누구도 당신의 추리를 믿지 않는다.</p>
      <div className="failure-actions">
        <button ref={retryRef} className="btn primary" disabled={busy} onClick={onRetry}>
          재도전
        </button>
        <button className="btn" disabled={busy} onClick={onGiveUp}>
          진상 보기
        </button>
      </div>
      <p className="muted small">
        재도전하면 모은 단서는 그대로 두고 신뢰도를 다시 채워 조사부터 한다. 진상을 보면 이 사건은 끝난다.
      </p>
    </main>
  )
}

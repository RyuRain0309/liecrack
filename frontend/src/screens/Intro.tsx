import { Sprite } from '../components/Sprite'
import { ida } from '../josa'
import type { GameView } from '../types'
import { DETECTIVE_SPRITE } from '../world/look'

interface Props {
  view: GameView
  busy: boolean
  onStart: () => void
}

/**
 * 사건 브리핑: 무슨 일이 언제 어디서 일어났는지만 알리고 바로 조사로 들어간다.
 * 피해자·용의자·승무원은 미리 알려 주지 않는다. 시신을 살피고 사람들과 말을 나누며 알아내고, 알아낸 것은 수첩에 남는다.
 */
export function Intro({ view, busy, onStart }: Props) {
  const c = view.caseInfo
  return (
    <main className="page briefing">
      <section className="window briefing-window" aria-labelledby="briefing-title">
        <Sprite sprite={DETECTIVE_SPRITE} />
        <div>
          <p className="window-label">사건 브리핑</p>
          <h1 id="briefing-title">{c.title}</h1>
          <p className="lead">{c.intro}</p>
          <p className="muted small">
            당신은 {ida(c.detectiveName)}. 누가 무엇을 알고 있는지는 배를 돌며 직접 알아내야 한다. 알아낸 것은 수첩에 남는다.
          </p>
          <button className="btn primary" disabled={busy} onClick={onStart}>
            조사 시작
          </button>
        </div>
      </section>
    </main>
  )
}

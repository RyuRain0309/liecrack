import { Face } from '../components/Face'
import { ida } from '../josa'
import type { GameView } from '../types'
import { personSprite } from '../world/look'

interface Props {
  view: GameView
  busy: boolean
  onStart: () => void
}

export function Intro({ view, busy, onStart }: Props) {
  const c = view.caseInfo
  const suspects = view.people.filter((p) => p.suspect)
  const crew = view.people.filter((p) => !p.suspect)
  return (
    <main className="page narrow">
      <h1>{c.title}</h1>
      <p className="lead">{c.intro}</p>

      <section>
        <h2>피해자</h2>
        <p>
          <strong>{c.victimName}</strong> · {c.victimDescription}
        </p>
        <p className="muted small">발견 장소: {c.victimFoundAt}</p>
      </section>

      <section>
        <h2>용의자</h2>
        <ul className="rows">
          {suspects.map((s) => (
            <li key={s.npcId} className="person-row">
              <Face sprite={personSprite(s.npcId)} small />
              <div>
                <p>
                  <strong>{s.name}</strong> · {s.description}
                </p>
                <p className="muted small">지금 {s.roomName}에 있다.</p>
              </div>
            </li>
          ))}
        </ul>
      </section>

      <section>
        <h2>함께 조사하는 승무원</h2>
        <ul className="rows">
          {crew.map((p) => (
            <li key={p.npcId} className="person-row">
              <Face sprite={personSprite(p.npcId)} small />
              <div>
                <p>
                  <strong>{p.name}</strong> · {p.title} · {p.roomName}
                </p>
                <p className="muted small">감정 분야: {p.specialty}</p>
              </div>
            </li>
          ))}
        </ul>
      </section>

      <section>
        <h2>조사 방법</h2>
        <p>
          당신은 {ida(c.detectiveName)}. {c.mapName} 안을 자유롭게 오가며 조사 지점을 살피고 사람들에게 묻는다. 이동, 조사,
          질문에는 제한이 없다.
        </p>
        <p>
          현장에서 찾은 물건이나 기록은 맞는 승무원에게 감정을 맡기면 더 많은 것을 알 수 있다. 시신은 선의에게, 통신 기록은
          통신사에게 가져가는 식이다. 승무원에게는 근무 중 본 것과 승객들 이야기를 묻고, 막히면 조언을 구할 수 있다.
        </p>
        <p>
          용의자의 증언과 맞지 않는 단서를 찾으면 모순을 지적한다. 맞으면 숨기던 것을 털어놓고, 틀리면 신뢰도가 깎인다.
          신뢰도 {view.maxCredibility}칸을 모두 잃으면 수사에서 빠진다.
        </p>
        {view.aiEnabled && <p>질문 버튼 말고도 문장으로 직접 물을 수 있다. AI가 인물을 연기한다.</p>}
        <p>
          준비가 되면 범인을 지목한다. 범인은 마지막까지 반론을 늘어놓는다. 반론마다 맞는 증거를 내밀어 하나씩 무너뜨리면
          자백한다.
        </p>
      </section>

      <button className="btn primary" disabled={busy} onClick={onStart}>
        조사 시작
      </button>
    </main>
  )
}

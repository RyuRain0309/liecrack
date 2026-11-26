import type { ReactNode } from 'react'
import { Face } from '../components/Face'
import { HowtoScene } from '../components/HowtoScene'
import { ida } from '../josa'
import type { GameView, Person } from '../types'
import { HOWTO_SCENES, personSprite } from '../world/look'

interface Props {
  view: GameView
  busy: boolean
  onStart: () => void
}

/** 사건 소개: PC에서는 개요·피해자, 용의자·승무원, 조사 방법을 한 화면에 나란히 보여 준다. */
export function Intro({ view, busy, onStart }: Props) {
  const c = view.caseInfo
  const suspects = view.people.filter((p) => p.suspect)
  const crew = view.people.filter((p) => !p.suspect)
  return (
    <main className="page intro">
      <header className="intro-head">
        <div>
          <h1>{c.title}</h1>
          <p className="lead">{c.intro}</p>
        </div>
        <section aria-labelledby="victim-title">
          <h2 id="victim-title">피해자</h2>
          <p>
            <strong>{c.victimName}</strong> · {c.victimDescription}
          </p>
          <p className="muted small">발견 장소: {c.victimFoundAt}</p>
        </section>
      </header>

      <div className="intro-people">
        <section>
          <h2>용의자</h2>
          <ul className="rows">
            {suspects.map((s) => (
              <PersonRow key={s.npcId} person={s}>
                <p>
                  <strong>{s.name}</strong> <span className="muted small">지금 {s.roomName}</span>
                </p>
                <p className="small">{s.description}</p>
              </PersonRow>
            ))}
          </ul>
        </section>
        <section>
          <h2>함께 조사하는 승무원</h2>
          <ul className="rows">
            {crew.map((p) => (
              <PersonRow key={p.npcId} person={p}>
                <p>
                  <strong>{p.name}</strong> <span className="muted small">{p.title} · {p.roomName}</span>
                </p>
                <p className="small">감정 분야: {p.specialty}</p>
              </PersonRow>
            ))}
          </ul>
        </section>
      </div>

      <section className="howto">
        <div className="howto-head">
          <h2>조사 방법</h2>
          <p className="muted small">
            당신은 {ida(c.detectiveName)}.{view.aiEnabled && ' 버튼 말고 문장으로 직접 물어도 된다(AI가 인물을 연기한다).'}
          </p>
          <button className="btn primary" disabled={busy} onClick={onStart}>
            조사 시작
          </button>
        </div>
        <ol className="steps">
          <li>
            <HowtoScene scene={HOWTO_SCENES.investigate} label="탐정이 머리 위에 ?가 뜬 괘종시계 앞에서 Space를 누르는 그림">
              <kbd className="scene-key">Space</kbd>
            </HowtoScene>
            <h3>조사</h3>
            <p>?가 뜬 곳을 살피고 사람들에게 묻는다. 이동·조사·질문은 무제한.</p>
          </li>
          <li>
            <HowtoScene scene={HOWTO_SCENES.analyze} label="탐정이 의무실에서 선의에게 감정을 맡기는 그림">
              <span className="scene-chip">감정 의뢰</span>
            </HowtoScene>
            <h3>감정</h3>
            <p>찾은 물건은 맞는 승무원에게 감정을 맡긴다. 막히면 조언을 구한다.</p>
          </li>
          <li>
            <HowtoScene scene={HOWTO_SCENES.contradict} label="탐정이 용의자를 가리키며 모순을 지적하는 그림">
              <span className="scene-chip">모순 지적</span>
            </HowtoScene>
            <h3>모순 지적</h3>
            <p>증언과 맞지 않는 증거를 내민다. 틀리면 신뢰도 -1, 0이 되면 실패.</p>
          </li>
          <li>
            <HowtoScene scene={HOWTO_SCENES.accuse} label="탐정이 범인을 가리키자 범인이 움찔하는 그림">
              <span className="scene-mark">반론을 깼다</span>
            </HowtoScene>
            <h3>범인 지목</h3>
            <p>반론마다 증거를 내밀어 깨면 자백한다. 막히면 신뢰도 1을 내고 물러난다.</p>
          </li>
        </ol>
      </section>
    </main>
  )
}

function PersonRow({ person, children }: { person: Person; children: ReactNode }) {
  return (
    <li className="person-row">
      <Face sprite={personSprite(person.npcId)} size="small" />
      <div>{children}</div>
    </li>
  )
}

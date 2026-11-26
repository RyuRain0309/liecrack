import type { ReactNode } from 'react'
import { Face } from '../components/Face'
import { ida } from '../josa'
import type { GameView, Person } from '../types'
import { personSprite } from '../world/look'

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
                  <strong>{s.name}</strong> · {s.description}
                </p>
                <p className="muted small">지금 {s.roomName}에 있다.</p>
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
                  <strong>{p.name}</strong> · {p.title} · {p.roomName}
                </p>
                <p className="muted small">감정 분야: {p.specialty}</p>
              </PersonRow>
            ))}
          </ul>
        </section>
      </div>

      <section className="howto">
        <div className="howto-head">
          <h2>조사 방법</h2>
          <button className="btn primary" disabled={busy} onClick={onStart}>
            조사 시작
          </button>
        </div>
        <ol className="steps">
          <li>
            <h3>조사</h3>
            <p>
              당신은 {ida(c.detectiveName)}. {c.mapName} 안을 자유롭게 오가며 조사 지점을 살피고 사람들에게 묻는다.
              이동·조사·질문에는 제한이 없다.
              {view.aiEnabled && ' 문장으로 직접 물어도 된다(AI가 인물을 연기).'}
            </p>
          </li>
          <li>
            <h3>감정</h3>
            <p>
              찾은 물건이나 기록은 맞는 승무원에게 감정을 맡긴다. 시신은 선의에게, 통신 기록은 통신사에게. 승무원에게는
              근무 중 본 것과 승객 이야기를 묻고, 막히면 조언을 구한다.
            </p>
          </li>
          <li>
            <h3>모순 지적</h3>
            <p>
              용의자의 증언과 맞지 않는 단서를 내민다. 맞으면 숨기던 것을 털어놓고, 틀리면 신뢰도가 1 깎인다.{' '}
              {view.maxCredibility}칸을 모두 잃으면 수사에서 빠진다.
            </p>
          </li>
          <li>
            <h3>범인 지목</h3>
            <p>
              준비가 되면 범인을 지목한다. 반론마다 맞는 증거를 내밀어 모두 무너뜨리면 자백한다. 증거가 모자라면 신뢰도
              1을 내고 물러나 더 조사할 수 있다.
            </p>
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

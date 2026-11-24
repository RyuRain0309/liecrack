import { useState } from 'react'
import { Notebook } from '../components/Notebook'
import { PersonPanel } from '../components/PersonPanel'
import type { GameView, PlanPoint, PlanRoom, Progress, Topic } from '../types'

interface Props {
  view: GameView
  busy: boolean
  onMove: (roomId: string) => void
  onInvestigate: (pointId: string) => void
  onAsk: (npcId: string, topic: Topic) => void
  onAskAbout: (npcId: string, clueId: string) => void
  onChat: (npcId: string, message: string) => Promise<boolean>
  onContradict: (statementId: string, evidenceId: string) => void
  onAnalyze: (npcId: string, clueId: string) => void
  onAdvise: (npcId: string) => void
  onAccuse: () => void
}

type Selection = { kind: 'point'; id: string } | { kind: 'person'; id: string }

const POINT_PROGRESS: Record<Progress, string> = {
  NOT_YET: '아직 조사하지 않았다.',
  DONE: '조사했다. 지금은 더 볼 것이 없다.',
  NEW_LEAD: '새 단서 덕분에 다시 볼 것이 생겼다.',
}

/** 조사 화면: 평면도에서 지점이나 인물을 고르고, 오른쪽 패널에서 조사·질문·지적·감정을 한다. */
export function Investigate(props: Props) {
  const { view, busy, onMove, onInvestigate, onAccuse } = props
  const plan = view.plan!
  const [selected, setSelected] = useState<Selection | null>(null)

  const here = plan.rooms.find((r) => r.roomId === plan.currentRoomId)!
  const recent = view.log.slice(-3).reverse()
  const earlier = view.log.slice(0, -3)
  const point = selected?.kind === 'point' ? findPoint(plan.rooms, selected.id) : null
  const person = selected?.kind === 'person' ? view.people.find((p) => p.npcId === selected.id) : null
  const personName = (id: string) => view.people.find((p) => p.npcId === id)

  return (
    <main className="page">
      <header className="turnbar">
        <p>
          <span className="muted">지금 위치 · </span>
          <strong>{here.name}</strong>
        </p>
        <button className="btn" disabled={busy} onClick={onAccuse}>
          범인 지목하러 가기
        </button>
      </header>

      <div className="columns">
        <section className="plan-column" aria-label="배 평면도">
          <div className="plan-scroll">
            <div
              className="plan"
              style={{
                gridTemplateColumns: `repeat(${plan.cols}, minmax(0, 1fr))`,
                gridTemplateRows: `repeat(${plan.rows}, minmax(44px, auto))`,
              }}
            >
              {plan.rooms.map((room) => {
                const isHere = room.roomId === plan.currentRoomId
                return (
                  <div
                    key={room.roomId}
                    className={`room${isHere ? ' here' : ''}`}
                    style={{ gridColumn: `${room.x + 1} / span ${room.w}`, gridRow: `${room.y + 1} / span ${room.h}` }}
                  >
                    <button
                      className="room-name"
                      disabled={busy || isHere}
                      onClick={() => onMove(room.roomId)}
                    >
                      {room.name}
                      {isHere && <span className="here-mark">{view.caseInfo.detectiveName} 여기</span>}
                    </button>
                    <ul className="spots">
                      {room.points.map((p) => (
                        <li key={p.pointId}>
                          <button
                            className={`spot ${progressClass(p.progress)}`}
                            aria-pressed={selected?.kind === 'point' && selected.id === p.pointId}
                            onClick={() => setSelected({ kind: 'point', id: p.pointId })}
                          >
                            {p.name}
                          </button>
                        </li>
                      ))}
                      {room.people.map((id) => {
                        const p = personName(id)!
                        const newTopic = p.topics.some((t) => t.progress === 'NEW_LEAD')
                        return (
                          <li key={id}>
                            <button
                              className={`spot person${newTopic ? ' status-new' : ''}`}
                              aria-pressed={selected?.kind === 'person' && selected.id === id}
                              onClick={() => setSelected({ kind: 'person', id })}
                            >
                              <span className="muted">{p.suspect ? (p.cleared ? '혐의 풀림' : '용의자') : p.title}</span>{' '}
                              {p.name}
                            </button>
                          </li>
                        )
                      })}
                    </ul>
                  </div>
                )
              })}
            </div>
          </div>
          <p className="muted small plan-help">
            지점이나 사람을 누르면 자세한 내용과 할 수 있는 일이 나온다. 조사하거나 말을 걸면 그곳까지 걸어간다. 방 이름을
            누르면 그 방으로 간다. 이동, 조사, 질문에는 제한이 없다. 흐린 글씨는 이미 조사한 곳, 굵은 파란 글씨는 새로 볼
            것이 생긴 곳이다.
          </p>
        </section>

        <aside className="side">
          {person ? (
            <PersonPanel
              key={person.npcId}
              person={person}
              notes={view.notebook}
              aiEnabled={view.aiEnabled}
              busy={busy}
              onAsk={(topic) => props.onAsk(person.npcId, topic)}
              onAskAbout={(clueId) => props.onAskAbout(person.npcId, clueId)}
              onChat={(message) => props.onChat(person.npcId, message)}
              onContradict={props.onContradict}
              onAnalyze={(clueId) => props.onAnalyze(person.npcId, clueId)}
              onAdvise={() => props.onAdvise(person.npcId)}
            />
          ) : (
            <>
              {point ? (
                <section>
                  <h2>{point.name}</h2>
                  <p>{point.description}</p>
                  <p className="muted small">{POINT_PROGRESS[point.progress]}</p>
                  <button className="btn primary" disabled={busy} onClick={() => onInvestigate(point.pointId)}>
                    조사하기
                  </button>
                </section>
              ) : (
                <section>
                  <h2>{here.name}</h2>
                  <p>{here.description}</p>
                  <p className="muted small">평면도에서 조사할 곳이나 이야기할 사람을 고른다.</p>
                </section>
              )}
              {recent.length > 0 && (
                <section>
                  <h2>방금</h2>
                  <ol className="recent">
                    {recent.map((l, i) => (
                      <li key={view.log.length - i} className={`log-text${i > 0 ? ' muted' : ''}`}>
                        {l.text}
                      </li>
                    ))}
                  </ol>
                </section>
              )}
            </>
          )}
        </aside>
      </div>

      <section>
        <h2>수첩 {view.notebook.length}</h2>
        <Notebook notes={view.notebook} />
      </section>

      {earlier.length > 0 && (
        <details>
          <summary>지난 기록 {earlier.length}줄</summary>
          <ol className="log">
            {earlier.map((l, i) => (
              <li key={i} className="log-text">
                {l.text}
              </li>
            ))}
          </ol>
        </details>
      )}
    </main>
  )
}

function progressClass(progress: Progress): string {
  if (progress === 'NEW_LEAD') return 'status-new'
  if (progress === 'DONE') return 'visited'
  return ''
}

function findPoint(rooms: PlanRoom[], id: string): PlanPoint | null {
  for (const r of rooms) {
    const p = r.points.find((x) => x.pointId === id)
    if (p) return p
  }
  return null
}

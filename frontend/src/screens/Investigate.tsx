import { useState } from 'react'
import { Notebook } from '../components/Notebook'
import { SharedClues } from '../components/SharedClues'
import { iGa } from '../josa'
import type { GameView, PlanNpc, PlanPoint, PlanRoom, PointStatus } from '../types'

interface Props {
  view: GameView
  busy: boolean
  onMove: (roomId: string) => void
  onInvestigate: (pointId: string) => void
  onTalk: (npcId: string) => void
  onEndTurn: () => void
}

type Selection = { kind: 'point'; id: string } | { kind: 'npc'; id: string }

const POINT_STATUS: Record<PointStatus, string> = {
  NOT_VISITED: '아직 조사하지 않았다.',
  VISITED: '조사했다. 지금은 더 볼 것이 없다.',
  NEW_LEAD: '공유된 단서 덕분에 새로 볼 것이 있다.',
}

const NPC_STATUS: Record<PointStatus, string> = {
  NOT_VISITED: '아직 이야기하지 않았다.',
  VISITED: '이야기했다.',
  NEW_LEAD: '공유된 단서 덕분에 더 물어볼 것이 있다.',
}

/** 조사 화면: 배 평면도에서 지점·인물을 골라 걸어가고(무료), 행동 버튼으로 조사·대화(행동 1). */
export function Investigate({ view, busy, onMove, onInvestigate, onTalk, onEndTurn }: Props) {
  const me = view.player
  const plan = view.plan!
  const [selected, setSelected] = useState<Selection | null>(null)

  const here = plan.rooms.find((r) => r.roomId === plan.currentRoomId)!
  const recent = view.log.filter((l) => l.mine && l.round === view.round).slice(-3).reverse()
  const earlier = view.log.filter((l) => !recent.includes(l))

  const goTo = (room: PlanRoom) => {
    if (room.roomId !== plan.currentRoomId) onMove(room.roomId)
  }
  const pick = (room: PlanRoom, sel: Selection) => {
    setSelected(sel)
    goTo(room)
  }

  const point = selected?.kind === 'point' ? findPoint(plan.rooms, selected.id) : null
  const npc = selected?.kind === 'npc' ? findNpc(plan.rooms, selected.id) : null
  const noAp = me.ap === 0

  return (
    <main className="page">
      <header className="turnbar">
        <p>
          <span className="muted">
            라운드 {view.round}/{view.rounds} ·{' '}
          </span>
          <strong>{me.jobName}</strong>
        </p>
        <p className="ap" aria-label={`남은 행동 ${me.ap}`}>
          남은 행동 <strong>{me.ap}</strong>/{view.apPerRound}
        </p>
        <button className="btn primary" disabled={busy} onClick={onEndTurn}>
          조사 마치기
        </button>
      </header>

      <div className="columns">
        <section aria-label="배 평면도">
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
                    <button className="room-name" disabled={busy} onClick={() => goTo(room)}>
                      {room.name}
                      {isHere && <span className="here-mark">{me.jobName} 여기</span>}
                    </button>
                    <ul className="spots">
                      {room.points.map((p) => (
                        <li key={p.pointId}>
                          <button
                            className={`spot ${statusClass(p.status)}`}
                            aria-pressed={selected?.kind === 'point' && selected.id === p.pointId}
                            disabled={busy}
                            onClick={() => pick(room, { kind: 'point', id: p.pointId })}
                          >
                            {p.name}
                          </button>
                        </li>
                      ))}
                      {room.npcs.map((n) => (
                        <li key={n.npcId}>
                          <button
                            className={`spot person ${statusClass(n.status)}`}
                            aria-pressed={selected?.kind === 'npc' && selected.id === n.npcId}
                            disabled={busy}
                            onClick={() => pick(room, { kind: 'npc', id: n.npcId })}
                          >
                            <span className="muted">인물</span> {n.name}
                          </button>
                        </li>
                      ))}
                    </ul>
                  </div>
                )
              })}
            </div>
          </div>
          <p className="muted small plan-help">
            방 이름을 누르면 그 방으로 가고, 지점이나 인물을 누르면 그곳으로 가서 고른다. 이동에는 행동이 들지 않는다.
            평면도에는 {iGa(me.jobName)} 조사할 수 있는 곳만 보인다. 흐린 글씨는 이미 조사한 곳, 굵은 파란 글씨는 새로 볼 것이
            생긴 곳이다.
          </p>
        </section>

        <aside className="side">
          <section>
            {point ? (
              <Detail
                title={point.name}
                description={point.description}
                status={POINT_STATUS[point.status]}
                action="조사"
                disabled={busy || noAp}
                onAct={() => onInvestigate(point.pointId)}
              />
            ) : npc ? (
              <Detail
                title={npc.name}
                description={me.interviewQuestion ? `"${me.interviewQuestion}"` : ''}
                status={NPC_STATUS[npc.status]}
                action={me.interviewLabel}
                disabled={busy || noAp}
                onAct={() => onTalk(npc.npcId)}
              />
            ) : (
              <>
                <h2>{here.name}</h2>
                <p>{here.description}</p>
                <p className="muted small">평면도에서 조사할 곳이나 이야기할 인물을 고른다.</p>
              </>
            )}
            {noAp && <p className="muted small">이번 라운드 행동을 모두 썼다. 이동은 할 수 있다.</p>}
          </section>

          {recent.length > 0 && (
            <section>
              <h2>방금</h2>
              <ol className="recent">
                {recent.map((l, i) => (
                  <li key={i} className={`log-text${i > 0 ? ' muted' : ''}`}>
                    {l.text}
                  </li>
                ))}
              </ol>
            </section>
          )}

          <section>
            <h2>내가 찾은 단서</h2>
            <Notebook notes={view.notebook} />
          </section>

          <section>
            <h2>공유된 단서</h2>
            <SharedClues reports={view.reports} />
          </section>

          <details>
            <summary>지난 기록 {earlier.length}줄</summary>
            <ol className="log">
              {earlier.map((l, i) => (
                <li key={i} className={l.mine ? '' : 'muted'}>
                  <span className="small muted">{l.round}R</span> <span className="log-text">{l.text}</span>
                </li>
              ))}
            </ol>
          </details>
        </aside>
      </div>
    </main>
  )
}

interface DetailProps {
  title: string
  description: string
  status: string
  action: string
  disabled: boolean
  onAct: () => void
}

function Detail({ title, description, status, action, disabled, onAct }: DetailProps) {
  return (
    <>
      <h2>{title}</h2>
      {description && <p>{description}</p>}
      <p className="muted small">{status}</p>
      <button className="btn" disabled={disabled} onClick={onAct}>
        {action} <span className="muted">· 행동 1</span>
      </button>
    </>
  )
}

function statusClass(status: PointStatus): string {
  if (status === 'NEW_LEAD') return 'status-new'
  if (status === 'VISITED') return 'visited'
  return ''
}

function findPoint(rooms: PlanRoom[], id: string): PlanPoint | null {
  for (const r of rooms) {
    const p = r.points.find((x) => x.pointId === id)
    if (p) return p
  }
  return null
}

function findNpc(rooms: PlanRoom[], id: string): PlanNpc | null {
  for (const r of rooms) {
    const n = r.npcs.find((x) => x.npcId === id)
    if (n) return n
  }
  return null
}

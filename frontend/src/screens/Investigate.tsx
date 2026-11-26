import { useEffect, useMemo, useRef, useState } from 'react'
import { Notebook } from '../components/Notebook'
import { PersonDialog } from '../components/PersonDialog'
import { WorldCanvas, type Marker, type Target } from '../components/WorldCanvas'
import type { GameView, PlanPoint, Topic } from '../types'
import { ASSET_URL, preload } from '../world/assets'
import { buildWorld, type World } from '../world/build'
import { personSprite, PIXEL_FONT } from '../world/look'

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

/** 지금 열린 창. 조사 지점은 조사를 시작한 시점의 기록 길이를 기억해 그 뒤의 결과만 보여 준다. */
type Dialog = { kind: 'point'; id: string; from: number } | { kind: 'person'; id: string } | { kind: 'notebook' } | { kind: 'log' }

/** 조사 화면: 배를 걸어 다니며 조사 지점을 살피고 사람들과 이야기한다. */
export function Investigate(props: Props) {
  const { view, busy, onAccuse } = props
  const plan = view.plan!
  const [world, setWorld] = useState<World | null>(null)
  const [dialog, setDialog] = useState<Dialog | null>(null)
  const viewRef = useRef(view)
  useEffect(() => {
    viewRef.current = view
  })

  // 소품 크기로 자리를 잡으므로 그림을 다 불러온 뒤 맵을 만든다.
  // 방의 배치와 인물은 판 내내 그대로이므로 판마다 한 번만 만든다.
  // 캔버스는 글꼴을 스스로 내려받지 않으므로 이름표 글꼴도 미리 불러 둔다(실패하면 시스템 글꼴로 그린다).
  const gameId = view.gameId
  useEffect(() => {
    let alive = true
    const font = document.fonts.load(PIXEL_FONT).catch(() => [])
    Promise.all([preload(Object.keys(ASSET_URL)), font]).then(() => {
      if (alive) setWorld(buildWorld(viewRef.current.plan!, viewRef.current.people))
    })
    return () => {
      alive = false
    }
  }, [gameId])

  const markers = useMemo(() => {
    const m: Record<string, Marker> = {}
    for (const r of plan.rooms) {
      for (const p of r.points) {
        m[p.pointId] = p.visited ? '·' : '?'
      }
    }
    for (const p of view.people) {
      m[p.npcId] = p.lines.length === 0 ? '?' : '·'
    }
    return m
  }, [plan, view.people])

  const names = useMemo(() => {
    const n: Record<string, string> = {}
    for (const r of plan.rooms) for (const p of r.points) n[p.pointId] = p.name
    for (const p of view.people) n[p.npcId] = p.name
    return n
  }, [plan, view.people])

  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (e.key === 'Escape') setDialog(null)
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])

  function interact(t: Target) {
    if (t.kind === 'point') {
      setDialog({ kind: 'point', id: t.id, from: viewRef.current.log.length })
      props.onInvestigate(t.id)
    } else {
      setDialog({ kind: 'person', id: t.id })
    }
  }

  function enterRoom(roomId: string) {
    if (roomId !== viewRef.current.plan?.currentRoomId) props.onMove(roomId)
  }

  const here = plan.rooms.find((r) => r.roomId === plan.currentRoomId)!
  const person = dialog?.kind === 'person' ? view.people.find((p) => p.npcId === dialog.id) : null
  const point = dialog?.kind === 'point' ? findPoint(plan.rooms.flatMap((r) => r.points), dialog.id) : null

  return (
    <main className="page wide">
      <header className="turnbar">
        <p className="location">
          <span className="muted">지금 위치</span>
          <strong>{here.name}</strong>
        </p>
        <div className="turnbar-actions">
          <button className="btn" onClick={() => setDialog(dialog?.kind === 'notebook' ? null : { kind: 'notebook' })}>
            수첩 {view.notebook.length}
          </button>
          <button className="btn" onClick={() => setDialog(dialog?.kind === 'log' ? null : { kind: 'log' })}>
            기록
          </button>
          <button className="btn" disabled={busy} onClick={onAccuse}>
            {view.confrontPaused ? '최후의 반론으로 돌아가기' : '범인 지목하러 가기'}
          </button>
        </div>
      </header>

      <div className="stage">
        {world ? (
          <WorldCanvas
            world={world}
            startRoomId={plan.currentRoomId}
            storageKey={`honest-investigator.pos.${view.gameId}`}
            markers={markers}
            names={names}
            paused={dialog !== null}
            onInteract={interact}
            onEnterRoom={enterRoom}
            onNotebookKey={() => setDialog((d) => (d?.kind === 'notebook' ? null : { kind: 'notebook' }))}
          />
        ) : (
          <p className="stage-loading muted">배 안을 그리는 중…</p>
        )}

        {person && (
          <div className="dialog-wrap">
            <PersonDialog
              key={person.npcId}
              person={person}
              sprite={personSprite(person.npcId)}
              notes={view.notebook}
              aiEnabled={view.aiEnabled}
              busy={busy}
              onAsk={(topic) => props.onAsk(person.npcId, topic)}
              onAskAbout={(clueId) => props.onAskAbout(person.npcId, clueId)}
              onChat={(message) => props.onChat(person.npcId, message)}
              onContradict={props.onContradict}
              onAnalyze={(clueId) => props.onAnalyze(person.npcId, clueId)}
              onAdvise={() => props.onAdvise(person.npcId)}
              onClose={() => setDialog(null)}
            />
          </div>
        )}

        {point && dialog?.kind === 'point' && (
          <div className="dialog-wrap">
            <PointDialog
              point={point}
              lines={view.log.slice(dialog.from).filter((l) => !l.text.endsWith('이동했다.'))}
              titleOf={(id) => view.notebook.find((n) => n.clueId === id)?.title ?? id}
              busy={busy}
              onClose={() => setDialog(null)}
            />
          </div>
        )}

        {dialog?.kind === 'notebook' && (
          <section className="overlay" aria-label="수첩">
            <div className="overlay-head">
              <h2>수첩 {view.notebook.length}</h2>
              <button className="btn" onClick={() => setDialog(null)}>
                닫기
              </button>
            </div>
            <Notebook notes={view.notebook} />
          </section>
        )}

        {dialog?.kind === 'log' && (
          <section className="overlay" aria-label="기록">
            <div className="overlay-head">
              <h2>기록</h2>
              <button className="btn" onClick={() => setDialog(null)}>
                닫기
              </button>
            </div>
            <ol className="log">
              {view.log.map((l, i) => (
                <li key={i} className="log-text">
                  {l.text}
                </li>
              ))}
            </ol>
          </section>
        )}
      </div>

      <p className="muted small controls-help">
        <kbd>방향키</kbd>·<kbd>WASD</kbd> 걷기, <kbd>Space</kbd>·<kbd>Enter</kbd> 바라보는 사람·물건 조사, 클릭하면 그곳까지
        걷기, <kbd>Tab</kbd> 수첩, <kbd>Esc</kbd> 창 닫기. 머리 위 <span className="marker-sample">?</span>는 처음 보는 곳·안
        만난 사람, 작은 점은 조사한 곳. 새로 알아낸 것이 있으면 어디를 다시 볼지 떠올려 보고, 막히면 승무원에게 조언을
        구한다.
      </p>
    </main>
  )
}

interface PointDialogProps {
  point: PlanPoint
  lines: { text: string; clueIds: string[] }[]
  titleOf: (clueId: string) => string
  busy: boolean
  onClose: () => void
}

function PointDialog({ point, lines, titleOf, busy, onClose }: PointDialogProps) {
  const found = lines.flatMap((l) => l.clueIds)
  return (
    <section className="dialog" aria-label={point.name}>
      <div className="dialog-head">
        <h2>{point.name}</h2>
        <button className="btn dialog-close" onClick={onClose} aria-label="닫기">
          닫기
        </button>
      </div>
      {lines.length === 0 ? (
        <p className="dialog-text muted">{busy ? '살펴보는 중…' : point.description}</p>
      ) : (
        lines.map((l, i) => (
          <p key={i} className="dialog-text log-text">
            {l.text}
          </p>
        ))
      )}
      {found.length > 0 && <p className="note-meta">수첩에 기록: {found.map(titleOf).join(', ')}</p>}
    </section>
  )
}

function findPoint(points: PlanPoint[], id: string): PlanPoint | null {
  return points.find((p) => p.pointId === id) ?? null
}

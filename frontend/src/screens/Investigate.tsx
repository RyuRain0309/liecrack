import { useEffect, useMemo, useRef, useState } from 'react'
import { HowtoGuide } from '../components/HowtoGuide'
import { Notebook } from '../components/Notebook'
import { PersonDialog } from '../components/PersonDialog'
import { WorldCanvas, type Marker, type Target } from '../components/WorldCanvas'
import type { TalkRequest } from '../api'
import type { CaseInfo, GameView, PlanPoint } from '../types'
import { ASSET_URL, preload } from '../world/assets'
import { buildWorld, type World } from '../world/build'
import { personSprite, PIXEL_FONT } from '../world/look'

interface Props {
  view: GameView
  busy: boolean
  onMove: (roomId: string) => void
  onInvestigate: (pointId: string) => void
  onTalk: (req: TalkRequest) => Promise<boolean>
  onContradict: (statementId: string, evidenceId: string) => void
  onAccuse: () => void
}

/** 지금 열린 창. 조사 지점은 조사를 시작한 시점의 기록 길이를 기억해 그 뒤의 결과만 보여 준다. */
type Dialog =
  | { kind: 'point'; id: string; from: number }
  | { kind: 'person'; id: string }
  | { kind: 'notebook' }
  | { kind: 'log' }
  | { kind: 'help' }

/** 도움말(조사 방법)을 이 브라우저에서 본 적이 있는지. 처음 조사 화면에 들어오면 한 번 저절로 띄운다. */
const HELP_SEEN_KEY = 'honest-investigator.help-seen'

function firstVisit(): boolean {
  try {
    if (localStorage.getItem(HELP_SEEN_KEY)) return false
    localStorage.setItem(HELP_SEEN_KEY, '1')
    return true
  } catch {
    return false
  }
}

/** 조사 화면: 배를 걸어 다니며 조사 지점을 살피고 사람들과 이야기한다. */
export function Investigate(props: Props) {
  const { view, busy, onAccuse } = props
  const plan = view.plan!
  const [world, setWorld] = useState<World | null>(null)
  const [dialog, setDialog] = useState<Dialog | null>(() => (firstVisit() ? { kind: 'help' } : null))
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
      if (alive) {
        const v = viewRef.current
        setWorld(buildWorld(v.plan!, v.people, v.caseInfo.victimPointId))
      }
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

  // 처음 보는 사람은 이름 대신 "처음 보는 사람"(말을 걸면 자기를 소개한다). 시신 자리는 "○○의 시신"
  const caseInfo = view.caseInfo
  const names = useMemo(() => {
    const n: Record<string, string> = {}
    for (const r of plan.rooms) for (const p of r.points) n[p.pointId] = pointName(p, caseInfo)
    for (const p of view.people) n[p.npcId] = p.met ? p.name : '처음 보는 사람'
    return n
  }, [plan, view.people, caseInfo])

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
          <button className="btn" onClick={() => setDialog(dialog?.kind === 'help' ? null : { kind: 'help' })}>
            도움말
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
          <div className="dialog-wrap side">
            <PersonDialog
              key={person.npcId}
              person={person}
              sprite={personSprite(person.npcId)}
              notes={view.notebook}
              victimPointId={caseInfo.victimPointId}
              aiEnabled={view.aiEnabled}
              busy={busy}
              onTalk={(req) => props.onTalk({ npcId: person.npcId, ...req })}
              onContradict={props.onContradict}
              onClose={() => setDialog(null)}
            />
          </div>
        )}

        {point && dialog?.kind === 'point' && (
          <div className="dialog-wrap">
            <PointDialog
              point={point}
              name={pointName(point, caseInfo)}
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
              <h2>수첩</h2>
              <button className="btn" onClick={() => setDialog(null)}>
                닫기
              </button>
            </div>
            <Notebook caseInfo={caseInfo} people={view.people} notes={view.notebook} />
          </section>
        )}

        {dialog?.kind === 'help' && (
          <section className="overlay" aria-label="조사 방법">
            <div className="overlay-head">
              <h2>조사 방법</h2>
              <button className="btn" onClick={() => setDialog(null)}>
                닫기
              </button>
            </div>
            <HowtoGuide
              maxCredibility={view.maxCredibility}
              aiEnabled={view.aiEnabled}
              onClose={() => setDialog(null)}
            />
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
        <kbd>방향키</kbd>·<kbd>WASD</kbd> 걷기, <kbd>Space</kbd>·<kbd>Enter</kbd> 조사·말 걸기, <kbd>Tab</kbd> 수첩,{' '}
        <kbd>Esc</kbd> 창 닫기. 머리 위 <span className="marker-sample">?</span>는 처음 보는 곳·처음 보는 사람, 작은 점은
        살펴본 곳. 새로 알아낸 것이 있으면 어디를 다시 볼지 떠올려 보고, 막히면 승무원에게 조언을 구한다.
      </p>
    </main>
  )
}

/** 시신이 있는 조사 지점은 "○○의 시신"으로 부른다(사건마다 자리가 다르다) */
function pointName(p: PlanPoint, c: CaseInfo): string {
  return p.pointId === c.victimPointId ? `${c.victimName}의 시신` : p.name
}

interface PointDialogProps {
  point: PlanPoint
  name: string
  lines: { text: string; clueIds: string[] }[]
  titleOf: (clueId: string) => string
  busy: boolean
  onClose: () => void
}

function PointDialog({ point, name, lines, titleOf, busy, onClose }: PointDialogProps) {
  const found = lines.flatMap((l) => l.clueIds)
  return (
    <section className="dialog" aria-label={name}>
      <div className="dialog-head">
        <h2>{name}</h2>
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

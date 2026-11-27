import { type ReactNode, useEffect, useMemo, useRef, useState } from 'react'
import { ClueModal } from '../components/ClueModal'
import { Face } from '../components/Face'
import { Notebook } from '../components/Notebook'
import { type Marker, type Stage, type Target, WorldCanvas } from '../components/WorldCanvas'
import { eulReul, eunNeun } from '../josa'
import { CONFIRM_KEYS, ignoreKey } from '../keys'
import type { GameView, Line, Mark } from '../types'
import { ASSET_URL, preload } from '../world/assets'
import { buildWorld, free, type World } from '../world/build'
import { DETECTIVE_SPRITE, GATHERING, gatheringSpots, personSprite, PIXEL_FONT } from '../world/look'

interface Props {
  /** 지금 화면(ACCUSE: 범인 고르기, CONFRONT: 최후의 반론) */
  view: GameView
  /** 지목·대결 도중 게임이 끝난 결과(REVEAL). 로비에서 마무리를 보여 준 뒤 onFinaleDone으로 결과 화면에 간다 */
  finale: GameView | null
  busy: boolean
  /** @returns 보냈는지(실패하면 지목하기 전으로 돌아간다) */
  onAccuse: (culprit: string) => Promise<boolean>
  onRebut: (evidenceId: string) => void
  onRetreat: () => void
  onCancel: () => void
  onFinaleDone: () => void
}

/** 대사창에 한 장씩 넘겨 보이는 말 */
interface Beat {
  /** ME는 탐정, null은 지문, 그 밖은 인물 id */
  who: string | null
  text: string
  mark?: Mark
  /** 이 장이 뜰 때 모인 사람들의 반응 */
  react?: '!' | '?'
  /** 탐정이 손가락으로 가리키는 장(넘기면 손을 내린다) */
  point?: boolean
  /** 이 장을 넘기면 결과 화면 */
  last?: boolean
}

const ME = 'me'
const NO_MARKERS: Record<string, Marker> = {}

/**
 * 범인 지목: 모두를 중앙 로비에 모은 장면. 로비를 걸어 다니다 범인 앞에서 Space로 지목하고(한 번 확인),
 * 맞으면 그 자리에서 최후의 반론이 이어진다. 반론과 대답은 화면 아래 대사창에 한 마디씩, 지금 반론에는 증거 제시와 물러나기.
 * 대결 중에는 범인과 탐정만 비추고, 반론을 깨면 모인 사람들 머리 위에 !. 끝나면 자백(또는 빗나간 지목)을 보여 준 뒤 결과로.
 */
export function Gathering({ view, finale, busy, onAccuse, onRebut, onRetreat, onCancel, onFinaleDone }: Props) {
  const a = view.accusation!
  const c = a.confront
  // 대결 데이터에는 이름만 있어 용의자 목록에서 찾는다
  const accusedId = c ? (a.suspects.find((s) => s.name === c.accusedName)?.id ?? null) : null
  const roomName = view.plan?.rooms.find((r) => r.roomId === GATHERING.room)?.name ?? '로비'

  const [scene, setScene] = useState<{ world: World; start: Stage['start'] } | null>(null)
  const [beats, setBeats] = useState<Beat[]>(() => opening(view, roomName))
  const [confirm, setConfirm] = useState<string | null>(null)
  const [accusing, setAccusing] = useState<string | null>(null)
  const [picking, setPicking] = useState(false)
  const [overlay, setOverlay] = useState<'notebook' | 'log' | null>(null)
  const [pointAt, setPointAt] = useState<number | null>(null)
  /** 대결 기록 중 이미 보여 준 줄 수 */
  const seen = useRef(c?.lines.length ?? 0)
  const viewRef = useRef(view)
  useEffect(() => {
    viewRef.current = view
  })

  // 조사 맵과 같은 배에서 사람들만 로비로 모은다. 그림과 글꼴을 다 불러온 뒤 판마다 한 번 만든다
  const gameId = view.gameId
  useEffect(() => {
    let alive = true
    const font = document.fonts.load(PIXEL_FONT).catch(() => [])
    Promise.all([preload(Object.keys(ASSET_URL)), font]).then(() => {
      const v = viewRef.current
      if (!alive || !v.plan) return
      const world = buildWorld(v.plan, v.people, v.caseInfo.victimPointId, {
        room: GATHERING.room,
        spots: gatheringSpots(v.people),
      })
      setScene({ world, start: startOf(world, v) })
    })
    return () => {
      alive = false
    }
  }, [gameId])

  // 대결에 새 말이 붙으면 대사창에 차례로 띄운다
  const lines = c?.lines
  useEffect(() => {
    if (!lines || lines.length <= seen.current) return
    const fresh = lines.slice(seen.current)
    seen.current = lines.length
    // 마지막이 새 반론이면 대사창의 "지금 반론"으로 보이므로 넘겨 보는 말에서 뺀다
    const tail = fresh[fresh.length - 1]
    const said = !tail.detective && tail.mark === 'NONE' ? fresh.slice(0, -1) : fresh
    setBeats((b) => [...b, ...said.map((l) => beatOf(l, accusedId))])
    setAccusing(null)
  }, [lines, accusedId])

  // 끝났으면 마지막 말(마지막 반론을 깬 대답과 자백, 헛짚은 반박)과 맺음 한 줄을 띄운다
  useEffect(() => {
    const r = finale?.reveal
    if (!finale || !r) return
    const all = finale.accusation?.confront?.lines ?? []
    const fresh = all.slice(seen.current)
    seen.current = all.length
    const end: Beat =
      r.ending === 'SOLVED'
        ? { who: null, text: `${r.culpritName}의 범행을 입증했다.`, react: '!', last: true }
        : r.ending === 'WRONG_CULPRIT'
          ? { who: null, text: `${eunNeun(r.accusedName ?? '지목한 사람')} 범인이 아니었다.`, react: '?', last: true }
          : { who: null, text: '신뢰를 모두 잃었다. 수사에서 빠진다.', last: true }
    setBeats((b) => [...b, ...fresh.map((l) => beatOf(l, r.culpritId)), end])
    setAccusing(null)
  }, [finale])

  const current = beats[0]

  const usable = c ? view.notebook.filter((n) => !c.missed.includes(n.clueId)).length : 0
  // 지금 깨야 할 반론: 표시 없는 범인의 마지막 말
  const claim = c ? [...c.lines].reverse().find((l) => !l.detective && l.mark === 'NONE') : undefined

  function nameOf(id: string): string {
    if (c && id === accusedId) return c.accusedName
    if (finale?.reveal?.culpritId === id) return finale.reveal.culpritName
    const p = view.people.find((x) => x.npcId === id)
    return p?.met ? p.name : '???'
  }

  function advance() {
    if (!current) return
    if (current.last) {
      onFinaleDone()
      return
    }
    if (current.point) setPointAt(null)
    setBeats((b) => b.slice(1))
  }

  async function accuse() {
    if (!confirm || busy) return
    const id = confirm
    setConfirm(null)
    setAccusing(id)
    setPointAt(performance.now())
    setBeats((b) => [...b, { who: ME, text: '범인은 바로 당신입니다.', point: true, react: '!' }])
    if (!(await onAccuse(id))) {
      setAccusing(null)
      setPointAt(null)
      setBeats([])
    }
  }

  function interact(t: Target) {
    if (t.kind !== 'person' || c || accusing || finale) return
    if (a.suspects.some((s) => s.id === t.id)) setConfirm(t.id)
  }

  const toggleNotebook = () => setOverlay((o) => (o === 'notebook' ? null : 'notebook'))

  // 대사창 키: Space·Enter는 다음·지목하기·증거 제시, Esc는 창 닫기·그만두기. 맵이 먼저 받은 키(걷기·Tab)는 건너뛴다
  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (e.defaultPrevented || picking || ignoreKey(e)) return
      if (e.code === 'Tab') {
        e.preventDefault()
        toggleNotebook()
        return
      }
      if (e.code === 'Escape') {
        if (overlay) setOverlay(null)
        else if (confirm) setConfirm(null)
        return
      }
      if (!CONFIRM_KEYS.has(e.code) || overlay) return
      e.preventDefault()
      // 누르고 있는 반복은 받지 않는다(한 장씩 넘긴다)
      if (e.repeat) return
      if (current) advance()
      else if (confirm) void accuse()
      else if (c && claim && !busy && !finale && usable > 0) setPicking(true)
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  })

  const targets = useMemo(() => new Set(a.suspects.map((s) => s.id)), [a.suspects])
  const names = useMemo(() => {
    const n: Record<string, string> = {}
    for (const p of view.people) if (p.suspect) n[p.npcId] = p.met ? p.name : '???'
    return n
  }, [view.people])
  const stage: Stage | null = scene && {
    room: GATHERING.room,
    start: scene.start,
    targets,
    lookAt: accusing ?? accusedId ?? finale?.reveal?.accusedId ?? null,
    spotlight: c ? accusedId : null,
    // 반응은 그 말이 떠 있는 동안만(맵이 처음 뜬 시각부터 잠깐)
    reaction: current?.react ? { mark: current.react, key: current } : null,
    pointAt,
  }
  const paused = !!current || !!confirm || !!accusing || !!c || !!finale || picking || overlay !== null

  let box: ReactNode = null
  if (current) {
    const speaker = current.who
    box = (
      <Speech
        sprite={speaker === ME ? DETECTIVE_SPRITE : speaker ? personSprite(speaker) : null}
        name={speaker === ME ? '나' : speaker ? nameOf(speaker) : null}
        mark={current.mark}
        narration={speaker === null}
        actions={
          <button className="btn primary" onClick={advance}>
            {current.last ? '결과 보기' : '다음'} <kbd>Space</kbd>
          </button>
        }
      >
        {current.text}
      </Speech>
    )
  } else if (confirm) {
    const met = view.people.find((p) => p.npcId === confirm)?.met
    box = (
      <Speech
        sprite={personSprite(confirm)}
        name={nameOf(confirm)}
        note={view.notebook.length === 0 ? '수첩이 비어 있다. 맞혀도 반론을 깰 증거가 없다.' : '틀리면 그대로 끝난다.'}
        actions={
          <>
            <button className="btn primary" disabled={busy} onClick={() => void accuse()}>
              지목하기 <kbd>Space</kbd>
            </button>
            <button className="btn" onClick={() => setConfirm(null)}>
              그만두기 <kbd>Esc</kbd>
            </button>
          </>
        }
      >
        {met ? `${eulReul(nameOf(confirm))} 범인으로 지목한다.` : '이 사람을 범인으로 지목한다.'}
      </Speech>
    )
  } else if (accusing) {
    box = (
      <Speech sprite={personSprite(accusing)} name={nameOf(accusing)}>
        …
      </Speech>
    )
  } else if (c && claim && accusedId && !finale) {
    box = (
      <Speech
        sprite={personSprite(accusedId)}
        name={c.accusedName}
        meta={`반론 ${c.number}/${c.total} · ${c.label}`}
        note={
          usable === 0
            ? '낼 증거가 남지 않았다. 물러나서 더 조사하자.'
            : view.credibility <= 1
              ? '마지막 신뢰도다. 물러나면 수사에서 빠진다.'
              : undefined
        }
        actions={
          <>
            <button className="btn primary" disabled={busy || usable === 0} onClick={() => setPicking(true)}>
              증거 제시 <kbd>Space</kbd>
            </button>
            <button className="btn" disabled={busy} onClick={onRetreat}>
              물러나기 · 신뢰도 -1
            </button>
          </>
        }
      >
        {claim.text}
      </Speech>
    )
  }

  return (
    <main className="page wide">
      <header className="turnbar">
        <p className="location">
          <span className="muted">모두 모였다</span>
          <strong>{roomName}</strong>
        </p>
        <div className="turnbar-actions">
          <button className="btn" onClick={toggleNotebook}>
            수첩 {view.notebook.length} <kbd>Tab</kbd>
          </button>
          {c ? (
            <button className="btn" onClick={() => setOverlay(overlay === 'log' ? null : 'log')}>
              기록
            </button>
          ) : (
            <button className="btn" disabled={busy || !!accusing || !!finale} onClick={onCancel}>
              조사로 돌아가기
            </button>
          )}
        </div>
      </header>

      <div className="stage">
        {scene && stage ? (
          <WorldCanvas
            world={scene.world}
            startRoomId={GATHERING.room}
            markers={NO_MARKERS}
            names={names}
            paused={paused}
            onInteract={interact}
            onNotebookKey={toggleNotebook}
            stage={stage}
          />
        ) : (
          <p className="stage-loading muted">모두를 {roomName}에 모으는 중…</p>
        )}

        {box && <div className="dialog-wrap">{box}</div>}

        {overlay === 'notebook' && (
          <section className="overlay" aria-label="수첩">
            <div className="overlay-head">
              <h2>수첩</h2>
              <button className="btn" onClick={() => setOverlay(null)}>
                닫기 <kbd>Esc</kbd>
              </button>
            </div>
            <Notebook caseInfo={view.caseInfo} people={view.people} notes={view.notebook} />
          </section>
        )}

        {overlay === 'log' && c && (
          <section className="overlay" aria-label="대결 기록">
            <div className="overlay-head">
              <h2>기록</h2>
              <button className="btn" onClick={() => setOverlay(null)}>
                닫기 <kbd>Esc</kbd>
              </button>
            </div>
            <ol className="log">
              {c.lines.map((l, i) => (
                <li key={i}>
                  <span className="who">{l.detective ? '나' : c.accusedName}</span>
                  {l.mark === 'BROKEN' && <span className="mark-broken">반론을 깼다</span>}
                  {l.mark === 'MISS' && <span className="mark-miss">헛짚었다 · 신뢰도 -1</span>}
                  <p className="log-text">{l.text}</p>
                </li>
              ))}
            </ol>
          </section>
        )}
      </div>

      {picking && c && (
        <ClueModal
          title="반론을 깨는 증거 고르기"
          against={{ label: `${c.accusedName}의 반론 ${c.number}/${c.total} · ${c.label}`, text: claim?.text ?? '' }}
          notes={view.notebook}
          exclude={c.missed}
          victimPointId={view.caseInfo.victimPointId}
          action="이 증거 제시"
          warning="틀리면 신뢰도가 1 깎인다. 한 번 헛짚은 증거는 같은 반론에 다시 낼 수 없다."
          busy={busy}
          onPick={(id) => {
            setPicking(false)
            onRebut(id)
          }}
          onClose={() => setPicking(false)}
        />
      )}
    </main>
  )
}

/** 대사창: 왼쪽 얼굴, 오른쪽 이름·표시·말과 단추. 지문은 얼굴·이름 없이 흐린 글자 */
function Speech(props: {
  sprite?: string | null
  name?: string | null
  meta?: string
  mark?: Mark
  narration?: boolean
  note?: string
  actions?: ReactNode
  children: ReactNode
}) {
  const { sprite, name, meta, mark, narration, note, actions, children } = props
  return (
    <section className="dialog speech" aria-live="polite">
      {sprite && <Face sprite={sprite} />}
      <div className="speech-body">
        {(name || meta || mark === 'BROKEN' || mark === 'MISS') && (
          <p className="speech-head">
            {name && <span className="speech-name">{name}</span>}
            {meta && <span className="muted small">{meta}</span>}
            {mark === 'BROKEN' && <span className="mark-broken">반론을 깼다</span>}
            {mark === 'MISS' && <span className="mark-miss">헛짚었다 · 신뢰도 -1</span>}
          </p>
        )}
        <p className={narration ? 'speech-text narration' : 'speech-text'}>{children}</p>
        {actions && <div className="speech-actions">{actions}</div>}
        {note && <p className="speech-note warning small">{note}</p>}
      </div>
    </section>
  )
}

/** 처음 띄우는 말: 모두를 모았다는 지문과 탐정의 첫마디. 대결로 돌아왔으면 지문만 */
function opening(v: GameView, roomName: string): Beat[] {
  if (v.accusation?.confront) return [{ who: null, text: `다시 모두를 ${roomName}에 모았다.` }]
  return [
    { who: null, text: `모두를 ${roomName}에 모았다.` },
    { who: ME, text: `${v.caseInfo.victimName} 씨 사건의 범인은 이 안에 있습니다.`, react: '!' },
  ]
}

/** 대결 기록 한 줄 → 대사창 한 장. 반론을 깬 대답에는 모인 사람들이 놀란다 */
function beatOf(l: Line, npcId: string | null): Beat {
  return {
    who: l.detective ? ME : npcId,
    text: l.text,
    mark: l.mark,
    react: l.mark === 'BROKEN' ? '!' : undefined,
  }
}

/** 탐정이 처음 설 칸: 로비 아래쪽 가운데에서 위를 본다. 대결로 돌아왔으면 범인 바로 앞 */
function startOf(world: World, v: GameView): Stage['start'] {
  const box = world.rooms.find((b) => b.id === GATHERING.room)
  const [dx, dy] = GATHERING.detective
  const c = v.accusation?.confront
  const id = c ? v.accusation?.suspects.find((s) => s.name === c.accusedName)?.id : undefined
  const t = id ? world.things.find((x) => x.id === id) : undefined
  if (t && free(world, t.fx, t.fy + 1)) return { x: t.fx, y: t.fy + 1, dir: 'up' }
  return { x: (box?.x0 ?? 0) + 1 + dx, y: (box?.y0 ?? 0) + 3 + dy, dir: 'up' }
}

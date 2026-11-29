import { type FormEvent, type ReactNode, useEffect, useMemo, useRef, useState } from 'react'
import { ClueModal } from '../components/ClueModal'
import { Face } from '../components/Face'
import { Notebook } from '../components/Notebook'
import { type Marker, type Stage, type Target, WorldCanvas } from '../components/WorldCanvas'
import { eulReul, iGa } from '../josa'
import { CONFIRM_KEYS, ignoreKey } from '../keys'
import { play } from '../sound'
import type { ConfrontLine, GameView, Mark } from '../types'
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
  /** 증거 내밀기(탐정이 쓴 말을 함께). @returns 보냈는지(실패하면 입력을 그대로 둔다) */
  onRebut: (evidenceId: string, message?: string) => Promise<boolean>
  /** 증거 없이 말하기(AI가 받아친다). @returns 보냈는지 */
  onTalk: (message: string) => Promise<boolean>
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
  /** 이 장을 넘기면 결과 화면 */
  last?: boolean
}

const ME = 'me'
const NO_MARKERS: Record<string, Marker> = {}
/** 전환 화면: 최소로 보이는 시간, 사라지는 시간(ms). 용의자 얼굴은 0.4초부터 0.2초 간격으로 나타난다 */
const CARD_MS = 2000
const CARD_FADE_MS = 300
/** 대결에서 한 번에 쓸 수 있는 말(서버와 같다) */
const MAX_MESSAGE = 300

/**
 * 범인 지목: 모두를 중앙 로비에 모은 장면. 들어올 때 전환 화면(사건 이름, "범인 지목", 용의자 얼굴 줄)을 2초쯤 띄운다.
 * 로비를 걸어 다니다 범인 앞에서 Space로 지목하고(한 번 확인),
 * 그 자리에서 최후의 반론이 이어진다. 누구를 지목해도 같은 모습이라 맞혔는지는 반론을 깨야 안다.
 * 반론과 대답은 화면 아래 대사창에 한 마디씩. 지금 반론 아래 입력줄에서 단서를 첨부하고 할 말을 써 보내면
 * 서버가 그 단서로 판정하고(AI가 있으면 지목당한 사람이 그 말에 맞춰 받아친다), 단서 없이 말만 하면 AI가 받아친다(판정 없음).
 * 대결 중에는 지목한 사람과 탐정만 비추고, 반론을 깨면 모인 사람들 머리 위에 !. 끝나면 자백(또는 빗나간 지목)을 보여 준 뒤 결과로.
 */
export function Gathering(props: Props) {
  const { view, finale, busy, onAccuse, onRebut, onTalk, onRetreat, onCancel, onFinaleDone } = props
  const a = view.accusation!
  const c = a.confront
  const accusedId = c?.accusedId ?? null
  const roomName = view.plan?.rooms.find((r) => r.roomId === GATHERING.room)?.name ?? '로비'

  const [scene, setScene] = useState<{ world: World; start: Stage['start'] } | null>(null)
  const [beats, setBeats] = useState<Beat[]>(() => opening(view, roomName))
  const [confirm, setConfirm] = useState<string | null>(null)
  const [accusing, setAccusing] = useState<string | null>(null)
  const [picking, setPicking] = useState(false)
  /** 대결 입력줄: 할 말, 첨부한 단서, 보내는 중 */
  const [text, setText] = useState('')
  const [attach, setAttach] = useState('')
  /** 보내는 중: 보낸 말(대답이 오기 전에 먼저 보인다)과 증거를 내밀었는지(들여다본다), 말만 했는지(대답을 기다린다) */
  const [sending, setSending] = useState<{ said: string; evidence: boolean } | null>(null)
  /** 기다리는 동안 먼저 보여 준 내 말: 대결 말이 오면 그 줄은 다시 넘기지 않고 바로 대답으로 */
  const shownSaid = useRef<string | null>(null)
  const unseen = (fresh: ConfrontLine[]) => {
    const said = shownSaid.current
    shownSaid.current = null
    return said !== null && fresh[0]?.npcId === null && fresh[0].text === said ? fresh.slice(1) : fresh
  }
  const inputRef = useRef<HTMLInputElement>(null)
  /** 단서를 첨부하고 나면 할 말을 바로 쓰거나 Enter로 보낼 수 있게 입력칸으로 */
  const focusInput = useRef(false)
  useEffect(() => {
    if (!focusInput.current) return
    focusInput.current = false
    inputRef.current?.focus()
  }, [attach])
  const [overlay, setOverlay] = useState<'notebook' | null>(null)
  /** 지목한 순간: 탐정은 그 자리에서 지목한 사람을 바라보고 머리 위 !, 화면이 짧게 흔들린다 */
  const [accuseAt, setAccuseAt] = useState<number | null>(null)
  // 범인을 고르러 들어올 때마다(물러났다 다시 와도) 전환 화면부터. 대결 도중에 다시 열었으면 바로 장면
  const [card, setCard] = useState<'show' | 'leaving' | null>(() => (view.phase === 'ACCUSE' ? 'show' : null))
  const [cardDue, setCardDue] = useState(false)
  /** 대결에서 오간 말 중 이미 보여 준 줄 수(물러났다 다시 왔으면 앞선 대결의 말은 본 것으로 친다) */
  const seen = useRef(a.lines.length)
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
  const lines = a.lines
  useEffect(() => {
    if (lines.length <= seen.current) return
    const fresh = unseen(lines.slice(seen.current))
    seen.current = lines.length
    if (fresh.length === 0) return
    // 마지막이 새 반론이면 대사창의 "지금 반론"으로 보이므로 넘겨 보는 말에서 뺀다
    const tail = fresh[fresh.length - 1]
    const said = tail.claim ? fresh.slice(0, -1) : fresh
    setBeats((b) => [...b, ...said.map(beatOf)])
    setAccusing(null)
  }, [lines])

  // 끝났으면 마지막 말(마지막 반론을 깬 대답과 자백, 헛짚은 반박)과 맺음 말을 띄운다.
  // 실패했으면 신뢰를 잃었다는 것만 말한다(지목이 틀렸는지는 말하지 않는다. 재도전할 수 있다)
  useEffect(() => {
    if (!finale) return
    const r = finale.reveal
    const all = finale.accusation?.lines ?? []
    const fresh = unseen(all.slice(seen.current))
    seen.current = all.length
    const end: Beat = r?.solved
      ? { who: null, text: `${r.culpritName}의 범행을 입증했다.`, react: '!', last: true }
      : { who: null, text: '신뢰를 모두 잃었다. 수사에서 빠진다.', last: true }
    setBeats((b) => [...b, ...fresh.map(beatOf), end])
    setAccusing(null)
  }, [finale])

  // 전환 화면은 최소 시간이 지나고 로비 그림이 준비되면(또는 넘기면) 흐려지며 사라진다
  useEffect(() => {
    if (card !== 'show') return
    const t = window.setTimeout(() => setCardDue(true), CARD_MS)
    return () => window.clearTimeout(t)
  }, [card])
  const cardLeaving = card === 'leaving' || (card === 'show' && cardDue && scene !== null)
  useEffect(() => {
    if (!cardLeaving) return
    const t = window.setTimeout(() => setCard(null), CARD_FADE_MS)
    return () => window.clearTimeout(t)
  }, [cardLeaving])
  const skipCard = () => setCard((v) => (v ? 'leaving' : v))

  const current = beats[0]

  const usable = c ? view.notebook.filter((n) => !c.missed.includes(n.clueId)).length : 0

  function nameOf(id: string): string {
    if (c && id === accusedId) return c.accusedName
    if (finale?.reveal?.culpritId === id) return finale.reveal.culpritName
    const p = view.people.find((x) => x.npcId === id)
    // 지목해서 맞선 적이 있으면 이름을 안다
    return p && (p.met || a.lines.some((l) => l.npcId === id)) ? p.name : '???'
  }

  function advance() {
    if (!current) return
    if (current.last) {
      onFinaleDone()
      return
    }
    play('next')
    setBeats((b) => b.slice(1))
  }

  // 한 장이 뜰 때: 깼으면·헛짚었으면 그 소리, 마지막 장이 해결이면 해결 소리
  useEffect(() => {
    if (!current) return
    if (current.mark === 'BROKEN') play('broken')
    else if (current.mark === 'MISS') play('miss')
    else if (current.last && finale?.reveal?.solved) play('solved')
    else if (current.who !== null && current.who !== ME) play('reply')
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [current])

  // 전환 화면이 뜰 때
  useEffect(() => {
    if (card === 'show') play('card')
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  async function accuse() {
    if (!confirm || busy) return
    const id = confirm
    setConfirm(null)
    setAccusing(id)
    setAccuseAt(performance.now())
    play('accuse')
    setBeats((b) => [...b, { who: ME, text: '범인은 바로 당신입니다.', react: '!' }])
    if (!(await onAccuse(id))) {
      setAccusing(null)
      setAccuseAt(null)
      setBeats([])
    }
  }

  // 단서를 붙이면 그 단서로 판정(AI 없이도 된다), 말만 보내면 AI가 받아친다
  const canSend = !busy && !sending && (attach !== '' || (view.aiEnabled && text.trim() !== ''))

  async function send(e: FormEvent) {
    e.preventDefault()
    if (!canSend) return
    const message = text.trim()
    const title = view.notebook.find((n) => n.clueId === attach)?.title
    const said = attach ? `${message || '이걸 보십시오.'} (${title ?? ''})` : message
    shownSaid.current = said
    setSending({ said, evidence: attach !== '' })
    const ok = attach ? await onRebut(attach, message || undefined) : await onTalk(message)
    setSending(null)
    if (!ok) shownSaid.current = null
    if (ok) {
      setText('')
      setAttach('')
    }
  }

  function interact(t: Target) {
    if (t.kind !== 'person' || c || accusing || finale) return
    if (a.suspects.some((s) => s.id === t.id)) setConfirm(t.id)
  }

  const toggleNotebook = () => {
    if (card) return
    setOverlay((o) => (o === 'notebook' ? null : 'notebook'))
  }

  // 수첩을 펴고 덮을 때 종이 소리(단추·Tab·Esc 어느 쪽으로 열고 닫든)
  const notebookShown = useRef(overlay === 'notebook')
  useEffect(() => {
    const shown = overlay === 'notebook'
    if (shown === notebookShown.current) return
    notebookShown.current = shown
    play(shown ? 'notebookOpen' : 'notebookClose')
  }, [overlay])

  // 대사창 키: Space·Enter는 다음·지목하기·단서 첨부(늘 오른쪽 아래 단추), Esc는 창 닫기·그만두기. 맵이 먼저 받은 키(걷기·Tab)는 건너뛴다
  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (e.defaultPrevented || picking || ignoreKey(e)) return
      // 전환 화면에서는 Space·Enter·Esc로 넘기기만 한다
      if (card) {
        if (CONFIRM_KEYS.has(e.code) || e.code === 'Escape') {
          e.preventDefault()
          if (!e.repeat) skipCard()
        }
        return
      }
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
      else if (c && !busy && !finale && usable > 0) setPicking(true)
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
    accuseAt,
  }
  const paused =
    card !== null || !!current || !!confirm || !!accusing || !!c || !!finale || picking || overlay !== null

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
          <button className="btn primary" data-sfx onClick={advance}>
            {current.last && finale?.reveal?.solved ? '결과 보기' : '다음'} <kbd>Space</kbd>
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
        note={
          view.notebook.length === 0
            ? '수첩이 비어 있다. 맞혀도 반론을 깰 증거가 없다.'
            : '범인이 아니면 어떤 증거로도 반론을 깰 수 없다.'
        }
        actions={
          <>
            <button className="btn" onClick={() => setConfirm(null)}>
              그만두기 <kbd>Esc</kbd>
            </button>
            {/* Space 단추는 늘 오른쪽 아래(다음과 같은 자리) */}
            <button className="btn primary" disabled={busy} onClick={() => void accuse()}>
              지목하기 <kbd>Space</kbd>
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
  } else if (c && sending) {
    // 보낸 말을 먼저 보여 주고, 그 아래에 기다리는 말
    box = (
      <Speech
        sprite={DETECTIVE_SPRITE}
        name="나"
        wait={sending.evidence ? `${iGa(c.accusedName)} 증거를 들여다본다…` : `${c.accusedName}의 대답을 기다린다…`}
      >
        {sending.said}
      </Speech>
    )
  } else if (c && !finale) {
    const attached = attach ? view.notebook.find((n) => n.clueId === attach) : undefined
    box = (
      <Speech
        sprite={personSprite(c.accusedId)}
        name={c.accusedName}
        meta={`반론 ${c.number}/${c.total} · ${c.label}`}
        warn={
          usable === 0
            ? '낼 단서가 남지 않았다. 물러나서 더 조사하자.'
            : view.credibility <= 1
              ? '마지막 신뢰도다. 헛짚거나 물러나면 수사에서 빠진다.'
              : undefined
        }
        input={
          <form className="chat-input" onSubmit={send}>
            {attached && (
              // 붙인 단서: 입력칸 앞에 제목 칩(빼기). 다른 단서로 바꾸려면 다시 단서 첨부
              <span className="attach-chip">
                <span className="clue-title">{attached.title}</span>
                <button type="button" className="link" disabled={busy} onClick={() => setAttach('')} aria-label="첨부 빼기">
                  빼기
                </button>
              </span>
            )}
            <label className="sr-only" htmlFor="confront-say">
              {c.accusedName}에게 할 말
            </label>
            <input
              id="confront-say"
              ref={inputRef}
              type="text"
              autoComplete="off"
              maxLength={MAX_MESSAGE}
              value={text}
              disabled={busy || (!view.aiEnabled && !attach)}
              placeholder={
                attach
                  ? '단서와 함께 할 말(비워도 된다)'
                  : view.aiEnabled
                    ? '직접 말하기. 반론은 단서를 첨부해야 깬다'
                    : 'AI가 연결되지 않아 단서 없이 말할 수는 없다'
              }
              onChange={(e) => setText(e.target.value)}
            />
            <button className="btn primary" type="submit" disabled={!canSend}>
              보내기
            </button>
            {/* Space 단추는 늘 오른쪽 아래(다음과 같은 자리) */}
            <button type="button" className="btn" disabled={busy || usable === 0} onClick={() => setPicking(true)}>
              단서 첨부 <kbd>Space</kbd>
            </button>
          </form>
        }
      >
        {c.claim}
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
          <button className="btn" data-sfx onClick={toggleNotebook}>
            수첩 {view.notebook.length} <kbd>Tab</kbd>
          </button>
          {c ? (
            // 대결 중 물러나기는 위쪽 줄에(아래 대사창은 크기를 그대로 둔다)
            <button className="btn" disabled={busy || !!finale || !!current || !!sending} onClick={onRetreat}>
              물러나기 · 신뢰도 -1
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
              <button className="btn" data-sfx onClick={() => setOverlay(null)}>
                닫기 <kbd>Esc</kbd>
              </button>
            </div>
            <Notebook caseInfo={view.caseInfo} people={view.people} notes={view.notebook} plan={view.plan} />
          </section>
        )}

      </div>

      {card && (
        // 넘기기는 키(Space·Enter·Esc)로도 된다
        <section
          className={cardLeaving ? 'title-card leaving' : 'title-card'}
          aria-label="범인 지목"
          onClick={skipCard}
        >
          <p className="title-card-case reveal">{view.caseInfo.title}</p>
          <h1 className="reveal" style={{ animationDelay: '120ms' }}>
            범인 지목
          </h1>
          <ul className="title-card-faces">
            {a.suspects.map((s, i) => (
              <li key={s.id} className="reveal" style={{ animationDelay: `${400 + i * 200}ms` }}>
                <Face sprite={personSprite(s.id)} size="xl" />
              </li>
            ))}
          </ul>
        </section>
      )}

      {picking && c && (
        <ClueModal
          title="반론을 깨는 증거 고르기"
          against={{ label: `${c.accusedName}의 반론 ${c.number}/${c.total} · ${c.label}`, text: c.claim }}
          notes={view.notebook}
          people={view.people}
          plan={view.plan}
          exclude={c.missed}
          victimPointId={view.caseInfo.victimPointId}
          initial={attach || undefined}
          action="첨부하기"
          warning="보내면 이 단서로 판정한다. 틀리면 신뢰도가 1 깎이고, 한 번 헛짚은 단서는 같은 반론에 다시 낼 수 없다."
          busy={busy}
          onPick={(id) => {
            focusInput.current = true
            setAttach(id)
            setPicking(false)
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
  /** 이름 줄 오른쪽의 경고(마지막 신뢰도 등) */
  warn?: string
  narration?: boolean
  /** 단추 줄 왼쪽의 경고 */
  note?: string
  /** 단추 줄 왼쪽의 흐린 말(대답을 기다리는 중) */
  wait?: string
  /** 말 아래 입력줄(대결: 첨부한 단서, 단서 첨부·할 말·보내기) */
  input?: ReactNode
  actions?: ReactNode
  children: ReactNode
}) {
  const { sprite, name, meta, mark, warn, narration, note, wait, input, actions, children } = props
  return (
    <section className="dialog speech bottom" aria-live="polite">
      {sprite && <Face sprite={sprite} size="xl" />}
      <div className="speech-body">
        {(name || meta || warn || mark === 'BROKEN' || mark === 'MISS') && (
          <p className="speech-head">
            {name && <span className="speech-name">{name}</span>}
            {meta && <span className="muted small">{meta}</span>}
            {mark === 'BROKEN' && <span className="mark-broken">반론을 깼다</span>}
            {mark === 'MISS' && <span className="mark-miss">헛짚었다 · 신뢰도 -1</span>}
            {warn && <span className="speech-warn warning small">{warn}</span>}
          </p>
        )}
        <p className={narration ? 'speech-text narration' : 'speech-text'}>{children}</p>
        {input ? (
          <div className="speech-input">{input}</div>
        ) : (
          (note || wait || actions) && (
            <div className="speech-foot">
              {wait && <p className="speech-note muted small">{wait}</p>}
              {note && <p className="speech-note warning small">{note}</p>}
              {actions && <div className="speech-actions">{actions}</div>}
            </div>
          )
        )}
      </div>
    </section>
  )
}

/** 처음 띄우는 말: 모두를 모았다는 지문과 탐정의 첫마디(물러났다 다시 모아도 같다). 대결 도중에 다시 열었으면 지문만 */
function opening(v: GameView, roomName: string): Beat[] {
  const gathered: Beat = { who: null, text: `모두를 ${roomName}에 모았다.` }
  if (v.accusation?.confront) return [gathered]
  return [gathered, { who: ME, text: `${v.caseInfo.victimName} 씨 사건의 범인은 이 안에 있습니다.`, react: '!' }]
}

/** 대결 말 한 줄 → 대사창 한 장. 반론을 깬 대답에는 모인 사람들이 놀란다 */
function beatOf(l: ConfrontLine): Beat {
  return {
    who: l.npcId ?? ME,
    text: l.text,
    mark: l.mark,
    react: l.mark === 'BROKEN' ? '!' : undefined,
  }
}

/** 탐정이 처음 설 칸: 로비 아래쪽 가운데에서 위를 본다. 대결 중에 다시 열었으면 지목한 사람 바로 앞 */
function startOf(world: World, v: GameView): Stage['start'] {
  const box = world.rooms.find((b) => b.id === GATHERING.room)
  const [dx, dy] = GATHERING.detective
  const id = v.accusation?.confront?.accusedId
  const t = id ? world.things.find((x) => x.id === id) : undefined
  if (t && free(world, t.fx, t.fy + 1)) return { x: t.fx, y: t.fy + 1, dir: 'up' }
  return { x: (box?.x0 ?? 0) + 1 + dx, y: (box?.y0 ?? 0) + 3 + dy, dir: 'up' }
}

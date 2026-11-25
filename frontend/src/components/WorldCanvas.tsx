import { useEffect, useRef } from 'react'
import { image } from '../world/assets'
import {
  approachTiles,
  at,
  findPath,
  free,
  Kind,
  roomAt,
  spawnIn,
  thingAt,
  TILE,
  type Thing,
  type World,
} from '../world/build'
import { DETECTIVE_SPRITE, FLOOR_SHEET } from '../world/look'

export type Dir = 'down' | 'up' | 'left' | 'right'
/** ? 처음 보는 곳·안 만난 사람, ! 새로 알아낼 것이 있음, · 이미 조사했고 지금은 더 없음 */
export type Marker = '?' | '!' | '·'

export interface Target {
  kind: 'point' | 'person'
  id: string
}

interface Props {
  world: World
  /** 처음 설 방(저장된 위치가 없을 때) */
  startRoomId: string
  /** 탐정 위치를 기억할 키(판마다) */
  storageKey: string
  /** 물건·사람 id → 머리 위 표시 */
  markers: Record<string, Marker>
  /** id → 이름(가까이 가면 보여 준다) */
  names: Record<string, string>
  /** 대사창이 열려 있으면 멈춘다 */
  paused: boolean
  onInteract: (t: Target) => void
  onEnterRoom: (roomId: string) => void
  /** 맵에 포커스가 있을 때 Tab */
  onNotebookKey: () => void
}

const STEP_MS = 150
/** 화면 가로에 보이는 타일 수(대략) */
const VIEW_TILES = 32
/** 개발용: 주소에 ?overview를 붙이면 배 전체를 한 화면에 그린다(배치 점검용) */
const OVERVIEW = import.meta.env.DEV && new URLSearchParams(location.search).has("overview")

const DIRS: Record<Dir, [number, number]> = { down: [0, 1], up: [0, -1], left: [-1, 0], right: [1, 0] }
/** 물리 키 위치(e.code)로 본다. 한글 입력 상태에서도 W·A·S·D가 그대로 동작한다. */
const KEY_DIR: Record<string, Dir> = {
  ArrowDown: 'down',
  ArrowUp: 'up',
  ArrowLeft: 'left',
  ArrowRight: 'right',
  KeyS: 'down',
  KeyW: 'up',
  KeyA: 'left',
  KeyD: 'right',
}
const INTERACT_KEYS = new Set(['Space', 'Enter', 'NumpadEnter', 'KeyZ'])

interface Walker {
  x: number
  y: number
  fromX: number
  fromY: number
  progress: number
  moving: boolean
  dir: Dir
  path: { x: number; y: number }[]
  /** 경로 끝에서 말을 걸 대상 */
  pending: Thing | null
}

function loadPos(key: string): { x: number; y: number; dir: Dir } | null {
  try {
    const raw = localStorage.getItem(key)
    return raw ? (JSON.parse(raw) as { x: number; y: number; dir: Dir }) : null
  } catch {
    return null
  }
}

function savePos(key: string, w: Walker) {
  try {
    localStorage.setItem(key, JSON.stringify({ x: w.x, y: w.y, dir: w.dir }))
  } catch {
    // 위치를 못 저장해도 게임은 계속된다
  }
}

/** 탑뷰 도트 맵. 방향키·WASD로 걷고 Space/Enter로 조사·대화, 클릭하면 그곳까지 걸어간다. */
export function WorldCanvas(props: Props) {
  const canvasRef = useRef<HTMLCanvasElement>(null)
  const propsRef = useRef(props)
  useEffect(() => {
    propsRef.current = props
  })

  useEffect(() => {
    const canvas = canvasRef.current!
    const ctx = canvas.getContext('2d')!
    const world = props.world
    const saved = loadPos(props.storageKey)
    const start =
      saved && free(world, saved.x, saved.y) ? saved : { ...spawnIn(world, props.startRoomId), dir: 'down' as Dir }
    const me: Walker = {
      x: start.x,
      y: start.y,
      fromX: start.x,
      fromY: start.y,
      progress: 1,
      moving: false,
      dir: start.dir,
      path: [],
      pending: null,
    }
    let currentRoom = roomAt(world, me.x, me.y)
    const held: Dir[] = []
    // 짧게 눌렀다 뗀 키도 한 칸은 걷게 한다
    let tapped: Dir | null = null
    const facing = new Map<string, Dir>()
    const doorFrame = world.doors.map(() => 0)
    let hover: Thing | null = null
    // 화면이 움직여도 마우스 아래 물건을 다시 찾도록 마지막 위치를 기억한다
    let mouse: MouseEvent | null = null
    let scale = 2
    let camX = 0
    let camY = 0
    let raf = 0
    let last = performance.now()
    let doorTick = 0

    function resize() {
      const dpr = window.devicePixelRatio || 1
      const rect = canvas.getBoundingClientRect()
      canvas.width = Math.round(rect.width * dpr)
      canvas.height = Math.round(rect.height * dpr)
      scale = OVERVIEW ? canvas.width / (world.cols * TILE) : Math.max(1, Math.round(canvas.width / (VIEW_TILES * TILE)))
    }

    function faced(): Thing | null {
      const [dx, dy] = DIRS[me.dir]
      return world.occupied.get(at(world, me.x + dx, me.y + dy)) ?? null
    }

    function interact(t: Thing | null) {
      if (!t || t.kind === 'decor') return
      if (t.kind === 'person') {
        // 말을 걸면 탐정 쪽으로 돌아본다
        const dx = me.x - t.fx
        const dy = me.y - t.fy
        facing.set(t.id, Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 'right' : 'left') : dy > 0 ? 'down' : 'up')
      }
      propsRef.current.onInteract({ kind: t.kind, id: t.id })
    }

    function face(t: Thing) {
      const cx = t.fx + (t.fw - 1) / 2
      const cy = t.fy + (t.fh - 1) / 2
      const dx = cx - me.x
      const dy = cy - me.y
      me.dir = Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 'right' : 'left') : dy > 0 ? 'down' : 'up'
    }

    function tryStep(dir: Dir): boolean {
      me.dir = dir
      const [dx, dy] = DIRS[dir]
      if (!free(world, me.x + dx, me.y + dy)) return false
      me.fromX = me.x
      me.fromY = me.y
      me.x += dx
      me.y += dy
      me.progress = 0
      me.moving = true
      return true
    }

    function arrived() {
      savePos(propsRef.current.storageKey, me)
      const room = roomAt(world, me.x, me.y)
      if (room && room !== currentRoom) {
        currentRoom = room
        propsRef.current.onEnterRoom(room)
      }
      if (me.path.length === 0 && me.pending) {
        const t = me.pending
        me.pending = null
        face(t)
        interact(t)
      }
    }

    function update(dt: number) {
      if (me.moving) {
        me.progress += dt / STEP_MS
        if (me.progress >= 1) {
          me.progress = 1
          me.moving = false
          arrived()
        }
      }
      if (!me.moving && !propsRef.current.paused) {
        const dir = held[held.length - 1] ?? tapped
        tapped = null
        if (dir) {
          me.path = []
          me.pending = null
          tryStep(dir)
        } else if (me.path.length > 0) {
          const next = me.path.shift()!
          const dirTo = (Object.keys(DIRS) as Dir[]).find(
            (d) => me.x + DIRS[d][0] === next.x && me.y + DIRS[d][1] === next.y,
          )
          if (!dirTo || !tryStep(dirTo)) {
            me.path = []
            me.pending = null
          }
        }
      }
      // 문: 탐정이 가까이 오면 열린다
      doorTick += dt
      if (doorTick > 40) {
        doorTick = 0
        world.doors.forEach((d, i) => {
          const near = Math.abs(me.x - (d.x + 0.5)) <= 2 && me.y >= d.y - 3 && me.y <= d.y + 4
          doorFrame[i] = near ? Math.min(11, doorFrame[i] + 1) : Math.max(0, doorFrame[i] - 1)
        })
      }
    }

    function draw(now: number) {
      const W = canvas.width
      const H = canvas.height
      ctx.imageSmoothingEnabled = false
      ctx.setTransform(1, 0, 0, 1, 0, 0)
      ctx.fillStyle = '#0d1420'
      ctx.fillRect(0, 0, W, H)

      const px = (me.fromX + (me.x - me.fromX) * me.progress) * TILE
      const py = (me.fromY + (me.y - me.fromY) * me.progress) * TILE
      const viewW = W / scale
      const viewH = H / scale
      const worldW = world.cols * TILE
      const worldH = world.rows * TILE
      camX = worldW <= viewW ? (worldW - viewW) / 2 : Math.min(Math.max(px + 8 - viewW / 2, 0), worldW - viewW)
      camY = worldH <= viewH ? (worldH - viewH) / 2 : Math.min(Math.max(py - viewH / 2, 0), worldH - viewH)
      ctx.setTransform(scale, 0, 0, scale, -Math.round(camX * scale), -Math.round(camY * scale))

      const x0 = Math.max(0, Math.floor(camX / TILE))
      const y0 = Math.max(0, Math.floor(camY / TILE))
      const x1 = Math.min(world.cols, Math.ceil((camX + viewW) / TILE) + 1)
      const y1 = Math.min(world.rows, Math.ceil((camY + viewH) / TILE) + 1)
      const floors = image(FLOOR_SHEET)

      for (let y = y0; y < y1; y++) {
        for (let x = x0; x < x1; x++) {
          const i = at(world, x, y)
          const k = world.kind[i]
          const dx = x * TILE
          const dy = y * TILE
          if (k === Kind.Floor) {
            if (floors) {
              ctx.drawImage(floors, world.src[i] * TILE, world.srcRow[i] * TILE, TILE, TILE, dx, dy, TILE, TILE)
            } else {
              ctx.fillStyle = '#5b5f6b'
              ctx.fillRect(dx, dy, TILE, TILE)
            }
          } else if (k === Kind.Face) {
            const box = world.rooms.find((b) => b.id === world.room[i])
            const sheet = box && image(box.look.wall.key)
            if (sheet) {
              ctx.drawImage(sheet, world.src[i] * TILE, world.srcRow[i] * TILE, TILE, TILE, dx, dy, TILE, TILE)
            } else {
              ctx.fillStyle = '#c9c3b5'
              ctx.fillRect(dx, dy, TILE, TILE)
            }
          } else if (k === Kind.Border) {
            drawBorder(x, y, dx, dy)
          }
        }
      }

      if (floors) {
        for (const r of world.rugs) {
          ctx.drawImage(floors, r.col * TILE, r.row * TILE, 48, 48, r.x * TILE, r.y * TILE, 48, 48)
        }
      }

      world.doors.forEach((d, n) => {
        const img = image(d.wall.door)
        if (img) {
          ctx.drawImage(img, doorFrame[n] * 32, 0, 32, 32, d.x * TILE, d.y * TILE, 32, 32)
        } else {
          ctx.fillStyle = '#3a2f28'
          ctx.fillRect(d.x * TILE, d.y * TILE, 32, 32)
        }
      })

      // 앞뒤 가림: 바닥에 닿는 줄(아래쪽)이 위인 것부터
      // 발 줄이 같으면 탐정을 위에 그린다(의자 위를 지나갈 때)
      const sprites: { foot: number; x: number; me?: boolean; drawIt: () => void }[] = []
      for (const t of world.things) {
        if (t.x * TILE > camX + viewW || (t.x + t.w) * TILE < camX) continue
        if (t.y * TILE > camY + viewH || (t.y + t.h) * TILE < camY) continue
        sprites.push({ foot: t.fy + t.fh, x: t.x, drawIt: () => drawThing(t, now) })
      }
      sprites.push({
        foot: me.fromY + (me.y - me.fromY) * me.progress + 1,
        x: me.x,
        me: true,
        drawIt: () => drawMe(px, py, now),
      })
      sprites.sort((a, b) => a.foot - b.foot || Number(!!a.me) - Number(!!b.me) || a.x - b.x)
      for (const s of sprites) s.drawIt()

      // 머리 위 표시와 이름(가장 위에)
      if (mouse) {
        const m = tileAt(mouse)
        hover = thingAt(world, m.x, m.y)
        canvas.style.cursor = hover ? 'pointer' : 'default'
      }
      const near = faced()
      for (const t of world.things) {
        if (t.kind === 'decor') continue
        const mark = propsRef.current.markers[t.id]
        if (mark) drawMarker(t, mark, now)
        if (t === near || t === hover) drawName(t)
      }
    }

    function drawBorder(x: number, y: number, dx: number, dy: number) {
      ctx.fillStyle = '#1c2230'
      ctx.fillRect(dx, dy, TILE, TILE)
      // 바닥·벽면과 맞닿은 쪽에 밝은 테두리
      ctx.fillStyle = '#dfe4ec'
      const open = (xx: number, yy: number) => {
        if (xx < 0 || yy < 0 || xx >= world.cols || yy >= world.rows) return false
        const k = world.kind[at(world, xx, yy)]
        return k === Kind.Floor || k === Kind.Face || k === Kind.Doorway
      }
      if (open(x, y - 1)) ctx.fillRect(dx, dy, TILE, 2)
      if (open(x, y + 1)) ctx.fillRect(dx, dy + TILE - 2, TILE, 2)
      if (open(x - 1, y)) ctx.fillRect(dx, dy, 2, TILE)
      if (open(x + 1, y)) ctx.fillRect(dx + TILE - 2, dy, 2, TILE)
    }

    function drawThing(t: Thing, now: number) {
      if (t.kind === 'person') {
        const dir = facing.get(t.id) ?? 'down'
        const img = image(`${t.sprite}/idle_${dir}`)
        const frame = Math.floor(now / 260 + t.fx) % 4
        if (img) ctx.drawImage(img, frame * 16, 0, 16, 32, t.x * TILE, t.y * TILE, 16, 32)
        else placeholder(t, '#c8a24a')
        return
      }
      // 벽 그림을 그대로 쓰는 조사 지점(예: 갑판 난간)
      if (!t.sprite) return
      const img = image(t.sprite)
      if (img) ctx.drawImage(img, t.x * TILE, t.y * TILE)
      else placeholder(t, t.kind === 'point' ? '#8f6b4a' : '#4d5566')
    }

    function placeholder(t: Thing, color: string) {
      ctx.fillStyle = color
      ctx.fillRect(t.x * TILE + 1, t.y * TILE + 1, t.w * TILE - 2, t.h * TILE - 2)
    }

    function drawMe(px: number, py: number, now: number) {
      const anim = me.moving ? 'walk' : 'idle'
      const img = image(`${DETECTIVE_SPRITE}/${anim}_${me.dir}`)
      const frame = me.moving ? Math.min(3, Math.floor(me.progress * 4)) : Math.floor(now / 260) % 4
      if (img) ctx.drawImage(img, frame * 16, 0, 16, 32, Math.round(px), Math.round(py) - TILE, 16, 32)
      else {
        ctx.fillStyle = '#e0c068'
        ctx.fillRect(px + 2, py - TILE + 4, 12, 26)
      }
    }

    function drawMarker(t: Thing, mark: Marker, now: number) {
      const cx = Math.round((t.x + t.w / 2) * TILE)
      if (mark === '·') {
        // 조사할 수 있는 곳이라는 것만 알려 주는 작은 점(움직이지 않는다)
        ctx.fillStyle = 'rgba(28, 34, 48, 0.75)'
        ctx.fillRect(cx - 2, t.y * TILE - 6, 5, 5)
        ctx.fillStyle = 'rgba(255, 255, 255, 0.8)'
        ctx.fillRect(cx - 1, t.y * TILE - 5, 3, 3)
        return
      }
      const bob = Math.round(Math.sin(now / 250) * 1)
      const top = t.y * TILE - 11 + bob
      ctx.fillStyle = '#1c2230'
      ctx.fillRect(cx - 5, top - 1, 10, 11)
      ctx.fillStyle = mark === '!' ? '#f2c14e' : '#ffffff'
      ctx.fillRect(cx - 4, top, 8, 9)
      ctx.fillStyle = '#1c2230'
      ctx.font = 'bold 8px system-ui, sans-serif'
      ctx.textAlign = 'center'
      ctx.textBaseline = 'middle'
      ctx.fillText(mark, cx, top + 5)
    }

    function drawName(t: Thing) {
      const name = propsRef.current.names[t.id]
      if (!name) return
      ctx.font = '7px system-ui, sans-serif'
      ctx.textAlign = 'center'
      ctx.textBaseline = 'middle'
      const cx = (t.x + t.w / 2) * TILE
      const y = (t.y + t.h) * TILE + 6
      const w = ctx.measureText(name).width + 6
      ctx.fillStyle = 'rgba(16, 20, 28, 0.85)'
      ctx.fillRect(Math.round(cx - w / 2), y - 5, Math.round(w), 10)
      ctx.fillStyle = '#ffffff'
      ctx.fillText(name, cx, y)
    }

    function loop(now: number) {
      const dt = Math.min(100, now - last)
      last = now
      update(dt)
      draw(now)
      raf = requestAnimationFrame(loop)
    }

    function tileAt(ev: MouseEvent): { x: number; y: number } {
      const rect = canvas.getBoundingClientRect()
      const dpr = canvas.width / rect.width
      const wx = ((ev.clientX - rect.left) * dpr) / scale + camX
      const wy = ((ev.clientY - rect.top) * dpr) / scale + camY
      return { x: Math.floor(wx / TILE), y: Math.floor(wy / TILE) }
    }

    function onKeyDown(e: KeyboardEvent) {
      if (e.code === 'Tab') {
        e.preventDefault()
        propsRef.current.onNotebookKey()
        return
      }
      if (propsRef.current.paused) return
      const dir = KEY_DIR[e.code]
      if (dir) {
        e.preventDefault()
        if (!held.includes(dir)) held.push(dir)
        tapped = dir
      } else if (INTERACT_KEYS.has(e.code)) {
        e.preventDefault()
        if (!me.moving) interact(faced())
      }
    }

    function onKeyUp(e: KeyboardEvent) {
      const dir = KEY_DIR[e.code]
      if (dir && held.includes(dir)) held.splice(held.indexOf(dir), 1)
    }

    function onClick(ev: MouseEvent) {
      canvas.focus()
      if (propsRef.current.paused) return
      const { x, y } = tileAt(ev)
      const t = thingAt(world, x, y)
      if (t) {
        const goals = approachTiles(world, t)
        const path = findPath(world, me, goals)
        if (path) {
          me.path = path
          me.pending = t
        }
        return
      }
      const path = free(world, x, y) ? findPath(world, me, new Set([at(world, x, y)])) : null
      if (path) {
        me.path = path
        me.pending = null
      }
    }

    function onMove(ev: MouseEvent) {
      mouse = ev
    }

    function onLeave() {
      mouse = null
      hover = null
    }

    function onBlur() {
      held.length = 0
      tapped = null
    }

    resize()
    const ro = new ResizeObserver(resize)
    ro.observe(canvas)
    canvas.addEventListener('keydown', onKeyDown)
    canvas.addEventListener('keyup', onKeyUp)
    canvas.addEventListener('click', onClick)
    canvas.addEventListener('mousemove', onMove)
    canvas.addEventListener('mouseleave', onLeave)
    canvas.addEventListener('blur', onBlur)
    canvas.focus()
    if (currentRoom && currentRoom !== props.startRoomId) props.onEnterRoom(currentRoom)
    raf = requestAnimationFrame(loop)
    return () => {
      cancelAnimationFrame(raf)
      ro.disconnect()
      canvas.removeEventListener('keydown', onKeyDown)
      canvas.removeEventListener('keyup', onKeyUp)
      canvas.removeEventListener('click', onClick)
      canvas.removeEventListener('mousemove', onMove)
      canvas.removeEventListener('mouseleave', onLeave)
      canvas.removeEventListener('blur', onBlur)
    }
    // 맵이 바뀔 때만 다시 시작한다. 나머지 값은 propsRef로 읽는다.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [props.world])

  // 대사창이 닫히면 다시 맵에 포커스
  useEffect(() => {
    if (!props.paused) canvasRef.current?.focus()
  }, [props.paused])

  return (
    <canvas
      ref={canvasRef}
      className="world"
      tabIndex={0}
      aria-label="배 안. 방향키나 WASD로 걷고, Space나 Enter로 바라보는 사람·물건을 조사한다. 클릭하면 그곳까지 걸어간다."
    />
  )
}

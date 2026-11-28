import { useEffect, useRef } from 'react'
import { CONFIRM_KEYS } from '../keys'
import { image } from '../world/assets'
import {
  acrossCounter,
  approachTiles,
  at,
  findPath,
  FOOT_HW,
  free,
  hitsSolid,
  Kind,
  personBehind,
  roomAt,
  spawnIn,
  thingAt,
  TILE,
  type Thing,
  type World,
  walkable,
} from '../world/build'
import { DETECTIVE_SPRITE, FLOOR_SHEET, PIXEL_FONT } from '../world/look'

export type Dir = 'down' | 'up' | 'left' | 'right'
/** ? 처음 보는 곳·안 만난 사람, · 이미 조사한 곳. 다시 볼 곳은 알려 주지 않는다(플레이어가 추리한다). */
export type Marker = '?' | '·'

export interface Target {
  kind: 'point' | 'person'
  id: string
}

/**
 * 범인 지목 장면(모두를 한 방에 모았다)에서만 쓰는 연출. 매 프레임 읽으므로 바꾸면 바로 보인다(start만 처음 한 번).
 */
export interface Stage {
  /** 이 방 바닥 안에서만 걷는다(문턱·통로로 나가지 않는다) */
  room: string
  /** 처음 설 칸(맵 칸)과 보는 방향 */
  start: { x: number; y: number; dir: Dir }
  /** 바라보거나 눌러서 고를 수 있는 사람(용의자). 나머지는 이름표도 띄우지 않는다 */
  targets: ReadonlySet<string>
  /** 탐정이 바라보고 모인 사람들이 돌아보는 사람(지목한 사람). 그 사람은 탐정을 본다 */
  lookAt: string | null
  /** 비추는 사람(대결 중인 범인): 그 사람과 탐정 둘레만 밝고 나머지는 어둡다 */
  spotlight: string | null
  /** 모인 사람들 머리 위 반응. key(대사 한 장)가 바뀔 때마다 새로 띄운다 */
  reaction: { mark: '!' | '?'; key: object } | null
  /** 지목한 순간(performance.now): 탐정은 그 자리에서 lookAt을 바라보고, 머리 위 !와 화면이 짧게 흔들린다 */
  accuseAt: number | null
}

interface Props {
  world: World
  /** 처음 설 방(저장된 위치가 없을 때) */
  startRoomId: string
  /** 탐정 위치를 기억할 키(판마다). 없으면 기억하지 않는다 */
  storageKey?: string
  /** 물건·사람 id → 머리 위 표시 */
  markers: Record<string, Marker>
  /** id → 이름(가까이 가면 보여 준다) */
  names: Record<string, string>
  /** 대사창이 열려 있으면 멈춘다 */
  paused: boolean
  onInteract: (t: Target) => void
  onEnterRoom?: (roomId: string) => void
  /** 맵에 포커스가 있을 때 Tab */
  onNotebookKey: () => void
  /** 범인 지목 장면 */
  stage?: Stage
}

/** 바라보는 것을 찾을 때 살피는 발 앞 거리(가로, 세로 픽셀): 가까운 곳부터 */
const REACH = [
  [7, 6],
  [12, 14],
] as const
/** 카운터 너머 사람과 "똑바로 마주 섰다"고 보는 가로 어긋남(픽셀). 사람 몸 폭의 절반쯤 */
const FACE_TO_FACE = 5
/** 모인 사람들 머리 위 반응(!, ?)을 띄워 두는 시간(ms) */
const REACT_MS = 1400
/** 지목한 순간 화면을 흔드는 시간(ms). 움직임 줄이기 설정이면 흔들지 않는다 */
const SHAKE_MS = 360
const REDUCED_MOTION = typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches
/** 짙은 벽의 밝은 테두리 색 */
const BORDER_LINE = '#e6dccb'
/** 걷는 속도(픽셀/초). 한 타일은 16픽셀 */
const SPEED = 84
/** Shift를 누르고 있으면 이만큼 빨리 달린다(걷는 그림도 그만큼 빨리 넘긴다) */
const RUN = 1.8
/**
 * 발 충돌 상자: 발끝(py)에서 좌우로 FOOT_HW.
 * 벽에는 위로 WALL_H(12): 위쪽 벽 앞에서 발이 바닥 칸 아래쪽에 서서 머리가 벽 정면을 한 칸만 덮는다.
 * 물건·사람에는 위로 BODY_H(4): 물건 그림의 실제 윤곽(build.ts 충돌 사각형)에 가까이 붙어 선다.
 */
const WALL_H = 12
const BODY_H = 4
/** 벽 모서리에 걸렸을 때 옆으로 밀어 주는 최대 거리(문 통과를 돕는다) */
const NUDGE = 10
/** 화면 가로에 보이는 타일 수(대략) */
const VIEW_TILES = 32
/** 개발용: 주소에 ?overview를 붙이면 배 전체를 한 화면에 그린다(배치 점검용) */
const OVERVIEW = import.meta.env.DEV && new URLSearchParams(location.search).has('overview')
/** 개발용: 주소에 ?hitbox를 붙이면 걸을 때 부딪히는 사각형을 빨갛게 겹쳐 그린다(충돌 점검용) */
const HITBOX = import.meta.env.DEV && new URLSearchParams(location.search).has('hitbox')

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

/** 탐정. 좌표는 픽셀이고 (px, py)는 발끝 가운데다. 칸에 묶이지 않고 8방향으로 걷는다. */
interface Walker {
  px: number
  py: number
  dir: Dir
  moving: boolean
  /** 걷기 애니메이션 시간(걷는 동안만 흐른다) */
  walkTime: number
  /** 클릭 이동의 경유점(픽셀, 칸 가운데) */
  path: { x: number; y: number }[]
  /** 경로 끝에서 말을 걸 대상 */
  pending: Thing | null
  /** 경로를 따라가다 막혀 있던 시간 */
  stuck: number
}

interface SavedPos {
  px: number
  py: number
  dir: Dir
}

function loadPos(key: string): SavedPos | null {
  try {
    const raw = localStorage.getItem(key)
    const v = raw ? (JSON.parse(raw) as Partial<SavedPos>) : null
    return v && typeof v.px === 'number' && typeof v.py === 'number' ? (v as SavedPos) : null
  } catch {
    return null
  }
}

function savePos(key: string, w: Walker) {
  try {
    localStorage.setItem(key, JSON.stringify({ px: w.px, py: w.py, dir: w.dir }))
  } catch {
    // 위치를 못 저장해도 게임은 계속된다
  }
}

/** 칸 가운데의 발끝 위치 */
const tileFoot = (x: number, y: number) => ({ x: x * TILE + 8, y: y * TILE + 12 })

/** 탑뷰 도트 맵. 방향키·WASD로 걷고(Shift를 누르고 있으면 달린다) Space/Enter로 조사·대화, 클릭하면 그곳까지 걸어간다. */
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
    const byId = new Map(world.things.map((t) => [t.id, t]))
    // 모두 모인 장면이면 그 방 바닥 안에서만 걷는다
    const confine = props.stage ? (world.rooms.find((b) => b.id === props.stage?.room) ?? null) : null
    const inConfine = (tx: number, ty: number) =>
      !confine || (tx > confine.x0 && ty >= confine.y0 + 3 && roomAt(world, tx, ty) === confine.id)
    /** 바라보거나 눌러서 고를 수 있는지(모인 장면에서는 용의자만) */
    const targetable = (t: Thing) => !propsRef.current.stage || propsRef.current.stage.targets.has(t.id)

    /** 발 상자가 벽(바닥이 아닌 칸)이나 물건·사람의 충돌 사각형에 걸리는지 */
    function blocked(px: number, py: number): boolean {
      const xs = [px - FOOT_HW, px + FOOT_HW - 0.01]
      const ys = [py - WALL_H, py - 0.01]
      for (const x of xs) {
        for (const y of ys) {
          const tx = Math.floor(x / TILE)
          const ty = Math.floor(y / TILE)
          if (!walkable(world, tx, ty) || !inConfine(tx, ty)) return true
        }
      }
      return hitsSolid(world, px, py, FOOT_HW, BODY_H)
    }

    // 머리 표시·이름표의 가로 가운데. 직원 카운터처럼 그 자리에 사람이 서 있으면 사람 얼굴을 가리지 않게
    // 같은 물건의 폭 안에서 가장 가까운, 사람과 겹치지 않는 자리로 옮긴다
    const anchors = new Map<Thing, number>()
    const people = world.things.filter((p) => p.kind === 'person')
    for (const t of world.things) {
      if (t.kind === 'decor') continue
      const center = Math.round((t.x + t.w / 2) * TILE)
      const top = t.y * TILE + (t.inset ?? 0) - 13
      const clear = (cx: number) =>
        !people.some(
          (p) => p !== t && cx + 6 > p.x * TILE + 2 && cx - 6 < p.x * TILE + 14 && top + 12 > p.y * TILE && top < (p.y + 2) * TILE,
        )
      let best = center
      if (!clear(center)) {
        for (let d = 1; d <= t.w * TILE; d++) {
          const options = [center - d, center + d].filter((cx) => cx - 5 >= t.x * TILE && cx + 5 <= (t.x + t.w) * TILE)
          const found = options.find(clear)
          if (found !== undefined) {
            best = found
            break
          }
        }
      }
      anchors.set(t, best)
    }
    const anchorX = (t: Thing) => anchors.get(t) ?? Math.round((t.x + t.w / 2) * TILE)

    const saved = props.storageKey ? loadPos(props.storageKey) : null
    let start: SavedPos
    if (props.stage) {
      const f = tileFoot(props.stage.start.x, props.stage.start.y)
      start = { px: f.x, py: f.y, dir: props.stage.start.dir }
    } else if (saved && !blocked(saved.px, saved.py)) {
      start = saved
    } else {
      const t = spawnIn(world, props.startRoomId)
      const f = tileFoot(t.x, t.y)
      start = { px: f.x, py: f.y, dir: 'down' }
    }
    const me: Walker = {
      px: start.px,
      py: start.py,
      dir: start.dir,
      moving: false,
      walkTime: 0,
      path: [],
      pending: null,
      stuck: 0,
    }
    /** 발이 딛고 있는 칸 */
    const tile = () => ({ x: Math.floor(me.px / TILE), y: Math.floor((me.py - 2) / TILE) })
    let currentRoom = roomAt(world, tile().x, tile().y)
    /** 한 번이라도 걸었는지(그 전까지 머리 위에 방향키를 띄운다) */
    let walked = false
    /** Shift를 누르고 있는지(달리기) */
    let running = false
    const held: Dir[] = []
    let saveTick = 0
    const facing = new Map<string, Dir>()
    let hover: Thing | null = null
    // 화면이 움직여도 마우스 아래 물건을 다시 찾도록 마지막 위치를 기억한다
    let mouse: MouseEvent | null = null
    let scale = 2
    let camX = 0
    let camY = 0
    let raf = 0
    let last = performance.now()
    /** 비추는 사람과 비추기 시작한 시각, 어둠을 그리는 판 */
    let spotId: string | null = null
    let spotAt = 0
    let shade: HTMLCanvasElement | null = null
    /** 지금 띄운 반응과 띄운 시각 */
    let reactKey: object | null = null
    let reactAt = 0

    function resize() {
      const dpr = window.devicePixelRatio || 1
      const rect = canvas.getBoundingClientRect()
      canvas.width = Math.round(rect.width * dpr)
      canvas.height = Math.round(rect.height * dpr)
      scale = OVERVIEW ? canvas.width / (world.cols * TILE) : Math.max(1, Math.round(canvas.width / (VIEW_TILES * TILE)))
    }

    /**
     * 바라보는 쪽 바로 앞의 물건·사람. 발 앞을 가까운 곳(가로 7, 세로 6픽셀)부터 먼 곳(가로 12, 세로 14픽셀)까지 살핀다:
     * 먼 곳만 보면 한 줄 깊이 카운터(진료 책상, 안내 데스크)에 바짝 붙었을 때 카운터를 건너뛰고 그 너머 칸을 짚는다.
     * 카운터·책상을 올려다보는데 그 너머에 선 사람과 똑바로 마주 서 있으면 그 사람이다(카운터를 사이에 두고 말을 건다).
     * 조금이라도 비켜 서면 카운터 자체를 조사한다.
     */
    function faced(): Thing | null {
      const [dx, dy] = DIRS[me.dir]
      const cy = me.py - 4
      // 바로 앞 줄(가운데)을 가까운 곳부터 먼 곳까지 먼저, 그다음 양옆으로 4픽셀 비낀 줄
      for (const s of [0, -4, 4]) {
        for (const [ax, ay] of REACH) {
          const x = me.px + dx * ax + (dy !== 0 ? s : 0)
          const y = cy + dy * ay + (dx !== 0 ? s / 2 : 0)
          const tx = Math.floor(x / TILE)
          const t = world.occupied.get(at(world, tx, Math.floor(y / TILE)))
          if (!t || !targetable(t)) continue
          if (me.dir === 'up' && t.kind !== 'person') {
            const p = personBehind(world, t, tx)
            return p && Math.abs(me.px - (p.fx * TILE + 8)) <= FACE_TO_FACE ? p : t
          }
          return t
        }
      }
      return null
    }

    function dirToward(fromX: number, fromY: number, toX: number, toY: number): Dir {
      const dx = toX - fromX
      const dy = toY - fromY
      return Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 'right' : 'left') : dy > 0 ? 'down' : 'up'
    }

    function interact(t: Thing | null) {
      if (!t || t.kind === 'decor') return
      if (t.kind === 'person') {
        // 말을 걸면 탐정 쪽으로 돌아본다
        facing.set(t.id, dirToward(t.fx * TILE + 8, t.fy * TILE + 12, me.px, me.py))
      }
      propsRef.current.onInteract({ kind: t.kind, id: t.id })
    }

    function face(t: Thing) {
      const cx = (t.fx + t.fw / 2) * TILE
      const cy = (t.fy + t.fh / 2) * TILE
      me.dir = dirToward(me.px, me.py - 3, cx, cy)
    }

    /** a에서 b까지 막힘 없이 걸어갈 수 있는지(클릭 경로를 곧게 펴는 데 쓴다) */
    function clearLine(ax: number, ay: number, bx: number, by: number): boolean {
      const n = Math.ceil(Math.hypot(bx - ax, by - ay) / 3)
      for (let i = 1; i <= n; i++) {
        if (blocked(ax + ((bx - ax) * i) / n, ay + ((by - ay) * i) / n)) return false
      }
      return true
    }

    /** 한 축으로 움직인다. 막히면 모서리를 비켜 가도록 다른 축으로 조금 밀어 준다. */
    function moveAxis(dx: number, dy: number): boolean {
      if (!blocked(me.px + dx, me.py + dy)) {
        me.px += dx
        me.py += dy
        return true
      }
      for (let n = 1; n <= NUDGE; n++) {
        for (const s of [n, -n]) {
          const ox = dy !== 0 ? s : 0
          const oy = dx !== 0 ? s : 0
          if (!blocked(me.px + dx + ox, me.py + dy + oy)) {
            // 비켜 가는 쪽으로는 천천히 미끄러진다
            const step = Math.sign(s) * Math.min(Math.abs(dx || dy), 1)
            if (!blocked(me.px + (dy !== 0 ? step : 0), me.py + (dx !== 0 ? step : 0))) {
              me.px += dy !== 0 ? step : 0
              me.py += dx !== 0 ? step : 0
              return true
            }
          }
        }
      }
      return false
    }

    function update(dt: number) {
      const paused = propsRef.current.paused
      let vx = 0
      let vy = 0
      if (!paused) {
        for (const d of held) {
          vx += DIRS[d][0]
          vy += DIRS[d][1]
        }
        if (vx !== 0 || vy !== 0) {
          // 키를 누르면 클릭 이동은 취소
          me.path = []
          me.pending = null
        } else if (me.path.length > 0) {
          // 곧게 갈 수 있으면 다음 경유점을 건너뛴다
          while (me.path.length > 1 && clearLine(me.px, me.py, me.path[1].x, me.path[1].y)) me.path.shift()
          const next = me.path[0]
          const dx = next.x - me.px
          const dy = next.y - me.py
          const dist = Math.hypot(dx, dy)
          if (dist < 1.5) {
            me.path.shift()
          } else {
            vx = dx / dist
            vy = dy / dist
          }
        }
      }
      const len = Math.hypot(vx, vy)
      let moved = false
      if (len > 0) {
        const step = (SPEED * (running ? RUN : 1) * dt) / 1000
        const sx = (vx / len) * step
        const sy = (vy / len) * step
        const beforeX = me.px
        const beforeY = me.py
        if (sx !== 0) moveAxis(sx, 0)
        if (sy !== 0) moveAxis(0, sy)
        moved = Math.hypot(me.px - beforeX, me.py - beforeY) > 0.01
        // 보는 방향: 가로 성분이 크면 좌우, 아니면 위아래
        me.dir = Math.abs(vx) >= Math.abs(vy) ? (vx > 0 ? 'right' : 'left') : vy > 0 ? 'down' : 'up'
        if (me.path.length > 0) {
          me.stuck = moved ? 0 : me.stuck + dt
          if (me.stuck > 300) {
            me.path = []
            me.pending = null
          }
        }
      }
      me.moving = moved
      if (moved) {
        me.walkTime += dt
        walked = true
      }
      // 모인 장면에서 지목한 사람이 있으면 그 사람을 본다
      const look = propsRef.current.stage?.lookAt
      const target = look ? byId.get(look) : undefined
      if (target && !moved) me.dir = dirToward(me.px, me.py - 3, target.fx * TILE + 8, target.fy * TILE + 8)

      if (!paused && me.path.length === 0 && me.pending) {
        const t = me.pending
        me.pending = null
        face(t)
        interact(t)
      }

      const here = tile()
      const room = roomAt(world, here.x, here.y)
      if (room && room !== currentRoom) {
        currentRoom = room
        propsRef.current.onEnterRoom?.(room)
      }
      saveTick += dt
      const key = propsRef.current.storageKey
      if (key && saveTick > 500) {
        saveTick = 0
        savePos(key, me)
      }
    }

    function draw(now: number) {
      const W = canvas.width
      const H = canvas.height
      ctx.imageSmoothingEnabled = false
      ctx.setTransform(1, 0, 0, 1, 0, 0)
      ctx.fillStyle = '#100b08'
      ctx.fillRect(0, 0, W, H)

      const px = me.px
      const py = me.py
      const viewW = W / scale
      const viewH = H / scale
      const worldW = world.cols * TILE
      const worldH = world.rows * TILE
      camX = worldW <= viewW ? (worldW - viewW) / 2 : Math.min(Math.max(px - viewW / 2, 0), worldW - viewW)
      camY = worldH <= viewH ? (worldH - viewH) / 2 : Math.min(Math.max(py - 12 - viewH / 2, 0), worldH - viewH)
      // 지목한 순간: 화면을 짧게 흔든다(점점 잦아든다)
      const accuseAt = propsRef.current.stage?.accuseAt
      if (accuseAt != null && !REDUCED_MOTION) {
        const age = now - accuseAt
        if (age >= 0 && age < SHAKE_MS) {
          const k = 1 - age / SHAKE_MS
          camX += Math.round(Math.sin(age / 16) * 3 * k)
          camY += Math.round(Math.cos(age / 22) * 2 * k)
        }
      }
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
            // 벽 그림 맨 윗줄은 짙은 테두리라, 위 벽의 밝은 테두리와 사이에 한 줄 빈틈처럼 보인다: 같은 밝은 색으로 덮는다
            if (y > 0 && world.kind[i - world.cols] === Kind.Border) {
              ctx.fillStyle = BORDER_LINE
              ctx.fillRect(dx, dy, TILE, 1)
            }
            // 통로와 맞닿은 벽 정면 모서리에 그림자: 벽 두께가 있는 출입구로 보이게
            ctx.fillStyle = 'rgba(0, 0, 0, 0.28)'
            if (x > 0 && world.kind[i - 1] === Kind.Floor) ctx.fillRect(dx, dy, 3, TILE)
            if (x < world.cols - 1 && world.kind[i + 1] === Kind.Floor) ctx.fillRect(dx + TILE - 3, dy, 3, TILE)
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

      // 앞뒤 가림: 바닥에 닿는 줄(아래쪽)이 위인 것부터
      // 발 줄이 같으면 탐정을 위에 그린다(의자 위를 지나갈 때)
      const sprites: { foot: number; x: number; me?: boolean; thing?: Thing; drawIt: () => void }[] = []
      for (const t of world.things) {
        if (t.x * TILE > camX + viewW || (t.x + t.w) * TILE < camX) continue
        if (t.y * TILE > camY + viewH || (t.y + t.h) * TILE < camY) continue
        sprites.push({
          foot: t.rect ? t.rect.y1 : (t.fy + t.fh) * TILE,
          x: t.x * TILE,
          thing: t,
          drawIt: () => drawThing(t, now),
        })
      }
      sprites.push({
        foot: py,
        x: px,
        me: true,
        drawIt: () => drawMe(px, py, now),
      })
      sprites.sort((a, b) => a.foot - b.foot || Number(!!a.me) - Number(!!b.me) || a.x - b.x)
      // 탐정보다 나중에(앞에) 그리는 것이 탐정 몸을 크게 가리면 반투명하게: 파라솔 천·잎 아래, 사람 뒤를 지날 때 탐정이 보이게
      const body = { x0: px - 6, y0: py - 26, x1: px + 6, y1: py - 4 }
      const bodyArea = (body.x1 - body.x0) * (body.y1 - body.y0)
      let afterMe = false
      for (const s of sprites) {
        if (s.me) {
          afterMe = true
          s.drawIt()
          continue
        }
        const v = s.thing?.vis
        let fade = false
        if (afterMe && v) {
          const ow = Math.min(v.x1, body.x1) - Math.max(v.x0, body.x0)
          const oh = Math.min(v.y1, body.y1) - Math.max(v.y0, body.y0)
          fade = ow > 0 && oh > 0 && (ow * oh) / bodyArea > 0.3
        }
        if (fade) ctx.globalAlpha = 0.5
        s.drawIt()
        if (fade) ctx.globalAlpha = 1
      }
      if (HITBOX) {
        ctx.fillStyle = 'rgba(255, 40, 40, 0.35)'
        for (const t of world.things) for (const r of t.rects ?? []) ctx.fillRect(r.x0, r.y0, r.x1 - r.x0, r.y1 - r.y0)
        ctx.fillStyle = 'rgba(40, 160, 255, 0.6)'
        ctx.fillRect(px - FOOT_HW, py - BODY_H, FOOT_HW * 2, BODY_H)
      }

      // 모인 장면: 대결 중인 범인과 탐정만 비추고, 반응(!, ?)은 어둠 위에 띄운다
      const st = propsRef.current.stage
      const spot = st?.spotlight ?? null
      if (spot !== spotId) {
        spotId = spot
        spotAt = now
      }
      const lit = spotId ? byId.get(spotId) : undefined
      if (lit) drawSpotlight(lit, now)
      const rk = st?.reaction?.key ?? null
      if (rk !== reactKey) {
        reactKey = rk
        reactAt = now
      }
      if (st?.reaction && now - reactAt < REACT_MS) {
        const focus = st.spotlight ?? st.lookAt
        for (const t of world.things) {
          if (t.kind === 'person' && t.id !== focus) drawReaction(t, st.reaction.mark, now - reactAt)
        }
      }
      // 지목한 순간 탐정 머리 위에도 !(그림의 머리는 발끝에서 26픽셀 위)
      if (st?.accuseAt != null && now - st.accuseAt < REACT_MS) {
        drawMark(Math.round(px), Math.round(py) - 26, '!', now - st.accuseAt)
      }

      // 머리 위 표시와 이름(가장 위에)
      if (mouse) {
        const m = tileAt(mouse)
        const h = thingAt(world, m.x, m.y)
        hover = h && targetable(h) ? h : null
        canvas.style.cursor = hover ? 'pointer' : 'default'
      }
      // 이름표(바라보는 것, 마우스를 올린 것)는 머리 표시를 다 그린 뒤에 그려 가려지지 않게 한다
      const near = faced()
      for (const t of world.things) {
        if (t.kind === 'decor') continue
        const mark = propsRef.current.markers[t.id]
        if (mark) drawMarker(t, mark, now)
      }
      // 누군가를 지목한 뒤(대결, 마무리)에는 이름표를 띄우지 않는다(누가 말하는지는 대사창에)
      const quiet = !!st?.lookAt || !!lit
      if (!quiet && hover && hover !== near) drawName(hover)
      if (!quiet && near && near.kind !== 'decor') drawName(near)
      // 처음 걷기 전까지 머리 위에 방향키. 바라보는 것이 있으면 그 이름표가 먼저다
      const named = near !== null && !!propsRef.current.names[near.id]
      if (!walked && !propsRef.current.paused && !named) drawMoveKeys(px, py)
    }

    function drawBorder(x: number, y: number, dx: number, dy: number) {
      ctx.fillStyle = '#1d150f'
      ctx.fillRect(dx, dy, TILE, TILE)
      // 짙은 벽(위에서 본 벽 윗면)은 맞닿은 모든 쪽(바닥, 벽 정면, 맵 바깥)에 밝은 테두리를 둘러 어디서나 같게 보이게 한다
      ctx.fillStyle = BORDER_LINE
      const open = (xx: number, yy: number) => {
        if (xx < 0 || yy < 0 || xx >= world.cols || yy >= world.rows) return true
        return world.kind[at(world, xx, yy)] !== Kind.Border
      }
      if (open(x, y - 1)) ctx.fillRect(dx, dy, TILE, 2)
      if (open(x, y + 1)) ctx.fillRect(dx, dy + TILE - 2, TILE, 2)
      if (open(x - 1, y)) ctx.fillRect(dx, dy, 2, TILE)
      if (open(x + 1, y)) ctx.fillRect(dx + TILE - 2, dy, 2, TILE)
      // 벽이 만나거나 꺾이는 안쪽 모서리(ㅓ ㅏ ㅗ ㅜ, ㄱ ㄴ): 양옆 칸이 벽이라 테두리를 긋지 않아도 대각선 칸이 트여 있으면
      // 두 테두리가 만나는 모서리 한 점이 비어 보인다. 그 점을 채워 테두리를 잇는다
      for (const [sx, sy] of [
        [-1, -1],
        [1, -1],
        [-1, 1],
        [1, 1],
      ]) {
        if (open(x + sx, y + sy) && !open(x + sx, y) && !open(x, y + sy)) {
          ctx.fillRect(sx < 0 ? dx : dx + TILE - 2, sy < 0 ? dy : dy + TILE - 2, 2, 2)
        }
      }
    }

    function drawThing(t: Thing, now: number) {
      if (t.kind === 'person') {
        const img = image(`${t.sprite}/idle_${personDir(t)}`)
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

    /** 사람이 보는 쪽: 말을 걸면 탐정 쪽. 모인 장면에서 누군가를 지목하면 그 사람은 탐정을, 나머지는 그 사람을 본다 */
    function personDir(t: Thing): Dir {
      const st = propsRef.current.stage
      const focus = st ? (st.spotlight ?? st.lookAt) : null
      const f = focus ? byId.get(focus) : undefined
      if (!f) return facing.get(t.id) ?? 'down'
      const x = t.fx * TILE + 8
      const y = t.fy * TILE + 12
      return f === t ? dirToward(x, y, me.px, me.py) : dirToward(x, y, f.fx * TILE + 8, f.fy * TILE + 12)
    }

    function placeholder(t: Thing, color: string) {
      ctx.fillStyle = color
      ctx.fillRect(t.x * TILE + 1, t.y * TILE + 1, t.w * TILE - 2, t.h * TILE - 2)
    }

    function drawMe(px: number, py: number, now: number) {
      // 발끝(py)이 그림 아래쪽에서 4픽셀 위에 오도록
      const x = Math.round(px - 8)
      const y = Math.round(py + 4 - 32)
      const anim = me.moving ? 'walk' : 'idle'
      const img = image(`${DETECTIVE_SPRITE}/${anim}_${me.dir}`)
      const frame = me.moving ? Math.floor(me.walkTime / (running ? 110 / RUN : 110)) % 4 : Math.floor(now / 260) % 4
      if (img) ctx.drawImage(img, frame * 16, 0, 16, 32, x, y, 16, 32)
      else {
        ctx.fillStyle = '#e0c068'
        ctx.fillRect(x + 2, y + 4, 12, 26)
      }
    }

    function drawMarker(t: Thing, mark: Marker, now: number) {
      // 그린 부분의 위 끝(위쪽을 비워 둔 소품은 빈 줄만큼 내린다)
      const top0 = t.y * TILE + (t.inset ?? 0)
      const cx = anchorX(t)
      if (mark === '·') {
        // 조사할 수 있는 곳이라는 것만 알려 주는 작은 점(움직이지 않는다)
        ctx.fillStyle = 'rgba(29, 21, 15, 0.75)'
        ctx.fillRect(cx - 2, top0 - 6, 5, 5)
        ctx.fillStyle = 'rgba(241, 233, 220, 0.85)'
        ctx.fillRect(cx - 1, top0 - 5, 3, 3)
        return
      }
      const bob = Math.round(Math.sin(now / 250) * 1)
      const top = top0 - 11 + bob
      ctx.fillStyle = '#1d150f'
      ctx.fillRect(cx - 5, top - 1, 10, 11)
      ctx.fillStyle = '#f1e9dc'
      ctx.fillRect(cx - 4, top, 8, 9)
      // 도트 글꼴은 맵 픽셀 칸에 맞춰 정수 좌표에 그린다(글자는 기준선 위 7픽셀, ?는 폭 4픽셀)
      ctx.fillStyle = '#1d150f'
      ctx.font = PIXEL_FONT
      ctx.textAlign = 'left'
      ctx.textBaseline = 'alphabetic'
      ctx.fillText(mark, cx - 2, top + 8)
    }

    /**
     * 범인과 탐정만 비춘다: 화면 전체를 어둡게 덮고 두 사람 둘레를 동그랗게 걷어 낸다(0.5초에 걸쳐 어두워진다).
     * 어둠은 화면 크기의 따로 그린 판에 그려 한 번에 덮는다(둥근 구멍 둘이 겹쳐도 깨끗하게).
     */
    function drawSpotlight(t: Thing, now: number) {
      const W = canvas.width
      const H = canvas.height
      if (!shade) shade = document.createElement('canvas')
      if (shade.width !== W || shade.height !== H) {
        shade.width = W
        shade.height = H
      }
      const s = shade.getContext('2d')
      if (!s) return
      const fade = Math.min(1, (now - spotAt) / 500)
      s.globalCompositeOperation = 'source-over'
      s.clearRect(0, 0, W, H)
      s.fillStyle = `rgba(10, 6, 4, ${0.62 * fade})`
      s.fillRect(0, 0, W, H)
      s.globalCompositeOperation = 'destination-out'
      const ox = Math.round(camX * scale)
      const oy = Math.round(camY * scale)
      // 사람 그림(16×32)의 몸 가운데
      for (const [hx, hy] of [
        [t.fx * TILE + 8, t.fy * TILE],
        [me.px, me.py - 12],
      ]) {
        const cx = hx * scale - ox
        const cy = hy * scale - oy
        const r = 26 * scale
        const g = s.createRadialGradient(cx, cy, r * 0.55, cx, cy, r)
        g.addColorStop(0, 'rgba(0, 0, 0, 1)')
        g.addColorStop(1, 'rgba(0, 0, 0, 0)')
        s.fillStyle = g
        s.beginPath()
        s.arc(cx, cy, r, 0, Math.PI * 2)
        s.fill()
      }
      ctx.save()
      ctx.setTransform(1, 0, 0, 1, 0, 0)
      ctx.drawImage(shade, 0, 0)
      ctx.restore()
    }

    /** 모인 사람 머리 위 반응 */
    function drawReaction(t: Thing, mark: '!' | '?', age: number) {
      drawMark(Math.round((t.x + t.w / 2) * TILE), t.y * TILE + (t.inset ?? 0), mark, age)
    }

    /** 머리 위 반응 상자: ?·! 표시와 같은 상자가 아래에서 톡 튀어 오른다. head는 그림의 머리 윗끝 */
    function drawMark(cx: number, head: number, mark: '!' | '?', age: number) {
      const rise = Math.min(1, age / 150)
      const top = Math.round(head - 8 - 3 * rise)
      ctx.fillStyle = '#1d150f'
      ctx.fillRect(cx - 5, top - 1, 10, 11)
      ctx.fillStyle = '#f1e9dc'
      ctx.fillRect(cx - 4, top, 8, 9)
      ctx.fillStyle = mark === '!' ? '#a8322a' : '#1d150f'
      ctx.font = PIXEL_FONT
      ctx.textAlign = 'left'
      ctx.textBaseline = 'alphabetic'
      ctx.fillText(mark, Math.round(cx - (ctx.measureText(mark).width - 1) / 2), top + 8)
    }

    /**
     * 이름표: 늘 물건·사람 위, 머리 표시(?) 위의 같은 자리. 어느 쪽에서 다가가도 움직이지 않고,
     * 위쪽 벽의 물건을 아래에서 올려다볼 때도 탐정을 가리지 않는다. 맵 맨 위에서는 화면 안으로 내린다.
     */
    function drawName(t: Thing) {
      const name = propsRef.current.names[t.id]
      if (!name) return
      ctx.font = PIXEL_FONT
      ctx.textAlign = 'left'
      ctx.textBaseline = 'alphabetic'
      // 글자 높이 7 + 위아래 2픽셀. 글자 폭에는 오른쪽 1픽셀 간격이 들어 있다.
      const w = Math.round(ctx.measureText(name).width) + 3
      const left = Math.round(anchorX(t) - w / 2)
      // 출렁이는 ? 표시(물건 위 13픽셀까지)와 1픽셀 띄운다
      const top = Math.max(Math.ceil(camY), t.y * TILE + (t.inset ?? 0) - 14 - 11)
      ctx.fillStyle = 'rgba(23, 17, 12, 0.88)'
      ctx.fillRect(left, top, w, 11)
      ctx.fillStyle = '#f1e9dc'
      ctx.fillText(name, left + 2, top + 9)
    }

    /** 처음 걷기 전까지 탐정 머리 위에 띄우는 방향키 네 개(↑ / ← ↓ →). 키 하나는 9×10, 짙은 테두리 */
    function drawMoveKeys(px: number, py: number) {
      const cx = Math.round(px)
      const top = Math.round(py) + 4 - 32 - 24
      const keys: [Dir, number, number][] = [
        ['up', 0, 0],
        ['left', -1, 1],
        ['down', 0, 1],
        ['right', 1, 1],
      ]
      for (const [dir, col, row] of keys) {
        const x = cx - 4 + col * 11
        const y = top + row * 12
        ctx.fillStyle = '#1d150f'
        ctx.fillRect(x - 1, y - 1, 11, 12)
        ctx.fillStyle = '#f1e9dc'
        ctx.fillRect(x, y, 9, 9)
        ctx.fillStyle = '#8f7650'
        ctx.fillRect(x, y + 9, 9, 1)
        // 화살표: 가운데(4, 4)를 중심으로 폭 5·높이 3(좌우는 3×5) 삼각형
        ctx.fillStyle = '#1d150f'
        for (let i = 0; i < 3; i++) {
          const len = 1 + i * 2
          if (dir === 'up') ctx.fillRect(x + 4 - i, y + 3 + i, len, 1)
          else if (dir === 'down') ctx.fillRect(x + 4 - i, y + 5 - i, len, 1)
          else if (dir === 'left') ctx.fillRect(x + 3 + i, y + 4 - i, 1, len)
          else ctx.fillRect(x + 5 - i, y + 4 - i, 1, len)
        }
      }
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
      running = e.shiftKey
      if (e.code === 'ShiftLeft' || e.code === 'ShiftRight') return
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
      } else if (CONFIRM_KEYS.has(e.code)) {
        // 누르고 있는 반복은 받지 않는다(결과 창을 닫자마자 같은 곳을 다시 조사하지 않게)
        if (e.repeat) return
        e.preventDefault()
        interact(faced())
      }
    }

    function onKeyUp(e: KeyboardEvent) {
      running = e.shiftKey
      const dir = KEY_DIR[e.code]
      if (dir && held.includes(dir)) held.splice(held.indexOf(dir), 1)
    }

    /** 칸 경로를 픽셀 경유점으로 바꾼다. 갈 수 없으면 false */
    function walkTo(goals: Set<number>, pending: Thing | null): boolean {
      const path = findPath(world, tile(), goals)
      if (!path) return false
      me.path = path.map((p) => tileFoot(p.x, p.y))
      me.pending = pending
      me.stuck = 0
      return true
    }

    function onClick(ev: MouseEvent) {
      canvas.focus()
      running = ev.shiftKey
      if (propsRef.current.paused) return
      const { x, y } = tileAt(ev)
      const hit = thingAt(world, x, y)
      const t = hit && targetable(hit) ? hit : null
      if (t) {
        // 카운터 뒤에 선 사람은 카운터 앞으로 가서 말을 건다(안쪽으로 돌아 들어가지 않게). 앞에 갈 수 없을 때만 옆으로
        const across = t.kind === 'person' ? acrossCounter(world, t) : null
        if (!across || !walkTo(new Set([at(world, across.x, across.y)]), t)) walkTo(approachTiles(world, t), t)
      } else if (free(world, x, y) && inConfine(x, y)) {
        walkTo(new Set([at(world, x, y)]), null)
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
      running = false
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
    if (currentRoom && currentRoom !== props.startRoomId) props.onEnterRoom?.(currentRoom)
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
      aria-label="배 안. 방향키나 WASD로 걷고(Shift를 누르면 달린다), Space나 Enter로 바라보는 사람·물건을 조사한다. 클릭하면 그곳까지 걸어간다."
    />
  )
}

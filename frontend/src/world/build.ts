import type { Person, PlanView } from '../types'
import { image } from './assets'
import {
  DEFAULT_POINT_SPRITE,
  DEFAULT_ROOM,
  PERSON_SPOT,
  personSprite,
  VICTIM_LOOK,
  ROOM_LOOK,
  type Place,
  type RoomLook,
} from './look'

export const TILE = 16
/** 평면도 격자 한 칸 = 4×4 타일. 방 바닥이 4~8줄쯤 된다. */
export const CELL = 4

export const Kind = {
  Void: 0,
  Floor: 1,
  /** 방 둘레의 벽(위에서 내려다본 벽 두께) */
  Border: 2,
  /** 위쪽 벽의 정면(2타일 높이) */
  Face: 3,
} as const

export interface RoomBox {
  id: string
  x0: number
  y0: number
  /** 끝(포함하지 않음) */
  x1: number
  y1: number
  look: RoomLook
}

/** 맵 위의 물건이나 사람. 좌표와 크기는 타일 단위. */
export interface Thing {
  id: string
  kind: 'point' | 'person' | 'decor'
  /** 소품은 에셋 키(비면 그리지 않는다), 사람은 스프라이트 폴더 */
  sprite: string
  room: string
  /** 그림의 왼쪽 위와 크기 */
  x: number
  y: number
  w: number
  h: number
  /** 밟을 수 없는(조사할 때 바라보는) 부분 */
  fx: number
  fy: number
  fw: number
  fh: number
  /** 그림 위쪽의 빈 줄(픽셀). 머리 표시·이름표는 그린 부분 바로 위에 둔다 */
  inset?: number
  /** 걸을 때 부딪히는 물건·사람(벽에 붙은 것, 바닥을 차지하지 않는 장식은 아니다) */
  solid?: boolean
  /** 걸을 때 부딪히는 사각형들(픽셀). 바닥에 닿은 부분과 거기서 이어진 부분만(buildSolids) */
  rects?: Rect[]
  /** rects를 모두 덮는 사각형. 그리는 순서(아래 끝)에 쓴다 */
  rect?: Rect
  /** 직원이 뒤에 서는 카운터(맨 위 줄이 직원 자리) */
  staff?: boolean
  /** 그림에서 실제로 칠해진 부분(바닥 그림자 뺌, 픽셀). 탐정을 가리는지 볼 때 쓴다 */
  vis?: Rect
}

/** 픽셀 사각형. x1·y1은 포함하지 않는다 */
export interface Rect {
  x0: number
  y0: number
  x1: number
  y1: number
}

/** 바닥에 깐 러그(3×3) */
export interface Rug {
  x: number
  y: number
  col: number
  row: number
}

export interface World {
  cols: number
  rows: number
  kind: Uint8Array
  /** 타일이 속한 방(벽 포함) */
  room: (string | null)[]
  /** 바닥 시트 [열, 행] 또는 벽 시트 열 */
  src: Int16Array
  srcRow: Int16Array
  rooms: RoomBox[]
  things: Thing[]
  rugs: Rug[]
  /** 물건이 차지한 타일 → 물건(바라보는 것·배치·카운터 판단용, 칸 단위) */
  occupied: Map<number, Thing>
  /** 칸 → 그 칸에 걸치는 충돌 사각형(걷기 판정용) */
  solidAt: Map<number, Rect[]>
  /** 칸 단위 길찾기에서 지나갈 수 있는 칸(1). 맵을 다 만든 뒤 충돌 사각형으로 채운다 */
  pass?: Uint8Array
}

/** 탐정 발 상자의 좌우 반폭(픽셀). 걷기 판정과 길찾기 칸 계산이 같이 쓴다 */
export const FOOT_HW = 5
/** 물건 그림의 위쪽 이만큼(픽셀)은 뒤에 설 수 있다: 뒤에 서면 발끝만 살짝 가려진다 */
const BEHIND = 4
/** 팩 소품의 바닥 그림자 색(충돌 윤곽에서 뺀다) */
const SHADOW = [143, 142, 160]

export const at = (w: World, x: number, y: number) => y * w.cols + x
export const inside = (w: World, x: number, y: number) => x >= 0 && y >= 0 && x < w.cols && y < w.rows

/** 사람이 서 있을 수 있는 칸인지(다른 사람·물건 제외 전) */
export function walkable(w: World, x: number, y: number): boolean {
  if (!inside(w, x, y)) return false
  const k = w.kind[at(w, x, y)]
  return k === Kind.Floor
}

/** 설 수 있는 칸: 맵을 만드는 동안은 물건이 차지하지 않은 칸, 다 만든 뒤에는 충돌 사각형에 걸리지 않는 칸 */
export function free(w: World, x: number, y: number): boolean {
  if (!walkable(w, x, y)) return false
  const i = at(w, x, y)
  return w.pass ? w.pass[i] === 1 : !w.occupied.has(i)
}

/** 발 상자(좌우 반폭 hw, 발끝 py에서 위로 h)가 물건·사람의 충돌 사각형에 걸리는지 */
export function hitsSolid(w: World, px: number, py: number, hw: number, h: number): boolean {
  const x0 = px - hw
  const x1 = px + hw
  const y0 = py - h
  const y1 = py
  for (let ty = Math.floor(y0 / TILE); ty <= Math.floor((y1 - 0.01) / TILE); ty++) {
    for (let tx = Math.floor(x0 / TILE); tx <= Math.floor((x1 - 0.01) / TILE); tx++) {
      for (const r of w.solidAt.get(at(w, tx, ty)) ?? []) {
        if (x0 < r.x1 && x1 > r.x0 && y0 < r.y1 && y1 > r.y0) return true
      }
    }
  }
  return false
}

/** 바닥에 닿은 세로줄로 볼 거리: 덩어리 맨 아래에서 이만큼(픽셀) 안에 아래 끝이 있는 줄 */
const FLOOR_K = 6
/** 한 덩어리의 세로줄에서 이보다 긴 틈(픽셀) 위는 공중에 떠 있는 부분으로 본다(파라솔 천) */
const GAP = 6
/** 한 소품 안에서 위아래로 쌓인 덩어리 사이 틈이 이보다 좁으면 메운다(소파와 탁자 사이에 끼어 서지 않게) */
const FILL = 16
/** 이보다 작은 덩어리(픽셀 수)는 막지 않는다(분수 물방울 같은 것) */
const SPECK = 12

const solidShapes = new Map<string, Rect[] | null>()
const paintBoxes = new Map<string, Rect | null>()

/**
 * 소품 그림에서 걸을 때 부딪히는 모양(그림 좌표의 사각형들). 바닥 그림자 색과 반투명 픽셀은 뺀다.
 * 1) 서로 붙은 픽셀끼리 덩어리로 나눈다: 소파·탁자·의자·사물함·벤치는 각자 제 바닥에 서 있다.
 * 2) 덩어리마다 세로줄의 맨 아래 부분(GAP보다 짧은 틈은 잇는다)만 본다. 그 위에 크게 떨어져 떠 있는 부분
 *    (기둥으로 이어진 파라솔 천)은 막지 않는다. 아래 끝이 덩어리 맨 아래 가까이 있는 줄(다리, 받침, 화분, 몸통)이 걸친
 *    가로 범위는 덩어리 맨 아래까지 막고(다리 사이로 들어가지 않게), 범위 밖으로 뻗은 부분(잎, 갓)은 그 높이에서만 막는다.
 * 3) 세로줄마다 덩어리들의 구간을 합치고, FILL보다 좁은 틈은 메운다. 위쪽 BEHIND픽셀은 뒤에 설 수 있게 남긴다.
 * 같은 구간의 이웃한 세로줄은 한 사각형으로 묶는다. 읽을 수 없으면 null.
 */
function solidShapeOf(key: string): Rect[] | null {
  if (solidShapes.has(key)) return solidShapes.get(key)!
  let shape: Rect[] | null = null
  const img = key ? image(key) : null
  if (img) {
    try {
      const W = img.naturalWidth
      const H = img.naturalHeight
      const c = document.createElement('canvas')
      c.width = W
      c.height = H
      const g = c.getContext('2d')
      if (g) {
        g.drawImage(img, 0, 0)
        const d = g.getImageData(0, 0, W, H).data
        const mask = new Uint8Array(W * H)
        const paint = { x0: W, y0: H, x1: 0, y1: 0 }
        for (let i = 0; i < W * H; i++) {
          const k = i * 4
          const shadow = d[k] === SHADOW[0] && d[k + 1] === SHADOW[1] && d[k + 2] === SHADOW[2]
          mask[i] = d[k + 3] >= 128 && !shadow ? 1 : 0
          if (mask[i]) {
            const x = i % W
            const y = (i - x) / W
            paint.x0 = Math.min(paint.x0, x)
            paint.y0 = Math.min(paint.y0, y)
            paint.x1 = Math.max(paint.x1, x + 1)
            paint.y1 = Math.max(paint.y1, y + 1)
          }
        }
        paintBoxes.set(key, paint.x1 > 0 ? paint : null)
        // 1) 덩어리(8방향으로 붙은 픽셀)
        const label = new Int32Array(W * H).fill(-1)
        const parts: number[][] = []
        for (let i = 0; i < W * H; i++) {
          if (!mask[i] || label[i] >= 0) continue
          const id = parts.length
          const stack = [i]
          const pixels: number[] = []
          label[i] = id
          while (stack.length > 0) {
            const p = stack.pop()!
            pixels.push(p)
            const px = p % W
            const py = (p - px) / W
            for (let dy = -1; dy <= 1; dy++) {
              for (let dx = -1; dx <= 1; dx++) {
                const nx = px + dx
                const ny = py + dy
                if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue
                const n = ny * W + nx
                if (mask[n] && label[n] < 0) {
                  label[n] = id
                  stack.push(n)
                }
              }
            }
          }
          parts.push(pixels)
        }
        // 2) 덩어리마다 세로줄 구간
        const spans: [number, number][][] = Array.from({ length: W }, () => [])
        parts.forEach((pixels, id) => {
          if (pixels.length < SPECK) return
          const inPart = (x: number, y: number) => label[y * W + x] === id
          let floor = -1
          const groups: ({ top: number; bottom: number } | null)[] = []
          for (let x = 0; x < W; x++) {
            let bottom = -1
            for (let y = H - 1; y >= 0; y--) {
              if (inPart(x, y)) {
                bottom = y
                break
              }
            }
            if (bottom < 0) {
              groups.push(null)
              continue
            }
            let top = bottom
            let gap = 0
            for (let y = bottom - 1; y >= 0; y--) {
              if (inPart(x, y)) {
                top = y
                gap = 0
              } else if (++gap > GAP) {
                break
              }
            }
            groups.push({ top, bottom })
            floor = Math.max(floor, bottom)
          }
          const touching = groups.map((gr, x) => (gr && floor - gr.bottom <= FLOOR_K ? x : -1)).filter((x) => x >= 0)
          const from = Math.min(...touching)
          const to = Math.max(...touching)
          groups.forEach((gr, x) => {
            if (!gr) return
            const y1 = x >= from && x <= to ? floor + 1 : gr.bottom + 1
            spans[x].push([Math.min(gr.top + BEHIND, y1 - 4), y1])
          })
        })
        // 3) 세로줄마다 구간을 합치고 좁은 틈을 메운다
        const merged = spans.map((list) => {
          const out: [number, number][] = []
          for (const [a, b] of [...list].sort((p, q) => p[0] - q[0])) {
            const last = out[out.length - 1]
            if (last && a - last[1] < FILL) last[1] = Math.max(last[1], b)
            else out.push([a, b])
          }
          return out
        })
        const rects: Rect[] = []
        const open = new Map<string, Rect>()
        merged.forEach((list, x) => {
          const next = new Map<string, Rect>()
          for (const [y0, y1] of list) {
            const k = `${y0},${y1}`
            const r = open.get(k)
            if (r && r.x1 === x) {
              r.x1 = x + 1
              next.set(k, r)
            } else {
              const nr = { x0: x, y0, x1: x + 1, y1 }
              rects.push(nr)
              next.set(k, nr)
            }
          }
          open.clear()
          next.forEach((v, k) => open.set(k, v))
        })
        shape = rects.length > 0 ? rects : null
      }
    } catch {
      shape = null
    }
  }
  solidShapes.set(key, shape)
  return shape
}

/**
 * 걸을 때 부딪히는 사각형을 만든다(맵을 다 만든 뒤 한 번).
 * 물건: 그림에서 바닥에 닿은 부분과 거기서 이어진 부분(solidShapeOf). 벽 정면에 걸친 부분은 벽이 막으므로 바닥부터.
 * 직원 카운터: 맨 위 줄(직원 자리)에서 사람이 서지 않은 칸은 통째로 막는다(카운터 안쪽으로 들어가지 않게).
 * 사람: 발이 닿는 칸 안(머리 쪽 칸은 비워 둔다. 사람 뒤를 지나갈 수 있게).
 * 그다음 칸 단위 길찾기용으로, 칸 가운데 세로줄(발 상자 폭)에 사각형이 걸리는 칸은 지나갈 수 없게 둔다.
 */
function buildSolids(w: World) {
  for (const t of w.things) {
    if (t.kind === 'person') {
      t.vis = { x0: t.x * TILE + 3, y0: t.y * TILE + 2, x1: t.x * TILE + 13, y1: (t.y + 2) * TILE }
      continue
    }
    if (!t.sprite) continue
    solidShapeOf(t.sprite)
    const b = paintBoxes.get(t.sprite)
    if (b) t.vis = { x0: t.x * TILE + b.x0, y0: t.y * TILE + b.y0, x1: t.x * TILE + b.x1, y1: t.y * TILE + b.y1 }
  }
  const add = (r: Rect) => {
    for (let ty = Math.floor(r.y0 / TILE); ty <= Math.floor((r.y1 - 0.01) / TILE); ty++) {
      for (let tx = Math.floor(r.x0 / TILE); tx <= Math.floor((r.x1 - 0.01) / TILE); tx++) {
        const i = at(w, tx, ty)
        const list = w.solidAt.get(i)
        if (list) list.push(r)
        else w.solidAt.set(i, [r])
      }
    }
  }
  for (const t of w.things) {
    if (!t.solid) continue
    let rects: Rect[]
    if (t.kind === 'person') {
      rects = [{ x0: t.fx * TILE + 3, y0: t.fy * TILE + 2, x1: t.fx * TILE + 13, y1: (t.fy + 1) * TILE }]
    } else {
      const shape = solidShapeOf(t.sprite)
      const px = t.x * TILE
      const py = t.y * TILE
      const box = w.rooms.find((b) => b.id === t.room)
      const floorTop = box ? (box.y0 + 3) * TILE : 0
      rects = (shape ?? [{ x0: 0, y0: (t.fy - t.y) * TILE, x1: t.w * TILE, y1: (t.fy - t.y + t.fh) * TILE }])
        .map((r) => ({ x0: px + r.x0, y0: Math.max(py + r.y0, floorTop), x1: px + r.x1, y1: py + r.y1 }))
        .filter((r) => r.y1 > r.y0)
      if (t.staff) {
        const y = t.fy - 1
        for (let x = t.fx; x < t.fx + t.fw; x++) {
          if (w.occupied.get(at(w, x, y))?.kind === 'person') continue
          rects.push({ x0: x * TILE, y0: y * TILE, x1: (x + 1) * TILE, y1: (y + 1) * TILE })
        }
      }
    }
    if (rects.length === 0) continue
    t.rects = rects
    t.rect = {
      x0: Math.min(...rects.map((r) => r.x0)),
      y0: Math.min(...rects.map((r) => r.y0)),
      x1: Math.max(...rects.map((r) => r.x1)),
      y1: Math.max(...rects.map((r) => r.y1)),
    }
    rects.forEach(add)
  }
  const pass = new Uint8Array(w.cols * w.rows)
  for (let y = 0; y < w.rows; y++) {
    for (let x = 0; x < w.cols; x++) {
      if (!walkable(w, x, y)) continue
      // 칸 가운데를 지나는 발 상자 폭, 칸 높이 전체
      const x0 = x * TILE + 8 - FOOT_HW
      const x1 = x * TILE + 8 + FOOT_HW
      const y0 = y * TILE
      const y1 = (y + 1) * TILE
      const hit = (w.solidAt.get(at(w, x, y)) ?? []).some((r) => x0 < r.x1 && x1 > r.x0 && y0 < r.y1 && y1 > r.y0)
      if (!hit) pass[at(w, x, y)] = 1
    }
  }
  w.pass = pass
}

const insets = new Map<string, number>()

/** 그림 위쪽의 투명한 줄 수(읽을 수 없으면 0). 소품마다 한 번만 센다 */
function insetOf(key: string): number {
  const cached = insets.get(key)
  if (cached !== undefined) return cached
  let n = 0
  const img = key ? image(key) : null
  if (img) {
    try {
      const c = document.createElement('canvas')
      c.width = img.naturalWidth
      c.height = img.naturalHeight
      const g = c.getContext('2d')
      if (g) {
        g.drawImage(img, 0, 0)
        const data = g.getImageData(0, 0, c.width, c.height).data
        outer: for (let y = 0; y < c.height; y++) {
          for (let x = 0; x < c.width; x++) if (data[(y * c.width + x) * 4 + 3] !== 0) break outer
          n++
        }
        if (n >= c.height) n = 0
      }
    } catch {
      n = 0
    }
  }
  insets.set(key, n)
  return n
}

function sizeOf(key: string): { w: number; h: number } {
  const img = key ? image(key) : null
  if (!img) return { w: 1, h: 1 }
  return { w: Math.max(1, Math.round(img.naturalWidth / TILE)), h: Math.max(1, Math.round(img.naturalHeight / TILE)) }
}

/** 평면도(방의 격자 위치·문)와 인물 배치로 타일 맵을 만든다. 같은 입력이면 늘 같은 맵이다. */
/** @param victimPointId 이 사건의 시신 자리. 그 조사 지점은 시신이 있는 그림으로 바꾼다(VICTIM_LOOK) */
export function buildWorld(plan: PlanView, people: Person[], victimPointId?: string): World {
  const cols = plan.cols * CELL
  const rows = plan.rows * CELL
  const w: World = {
    cols,
    rows,
    kind: new Uint8Array(cols * rows),
    room: new Array(cols * rows).fill(null),
    src: new Int16Array(cols * rows).fill(-1),
    srcRow: new Int16Array(cols * rows).fill(-1),
    rooms: [],
    things: [],
    rugs: [],
    occupied: new Map(),
    solidAt: new Map(),
  }

  for (const r of plan.rooms) {
    const box: RoomBox = {
      id: r.roomId,
      x0: r.x * CELL,
      y0: r.y * CELL,
      x1: (r.x + r.w) * CELL,
      y1: (r.y + r.h) * CELL,
      look: ROOM_LOOK[r.roomId] ?? DEFAULT_ROOM,
    }
    w.rooms.push(box)
    for (let y = box.y0; y < box.y1; y++) {
      for (let x = box.x0; x < box.x1; x++) w.room[at(w, x, y)] = r.roomId
    }
  }

  // 맞닿은 방은 벽 하나를 같이 쓴다: 오른쪽·아래쪽에 다른 방이 붙어 있으면 그쪽 방의 왼쪽·위쪽 벽이 경계가 된다.
  // 그래서 위아래 방 사이 벽은 윗면 1칸 + 정면 2칸, 좌우 방 사이 벽은 1칸이다.
  const otherRoomAt = (box: RoomBox, x: number, y: number) =>
    inside(w, x, y) && w.room[at(w, x, y)] !== null && w.room[at(w, x, y)] !== box.id
  for (const box of w.rooms) {
    for (let y = box.y0; y < box.y1; y++) {
      for (let x = box.x0; x < box.x1; x++) {
        const i = at(w, x, y)
        const right = x === box.x1 - 1 && !otherRoomAt(box, x + 1, y)
        const bottom = y === box.y1 - 1 && !otherRoomAt(box, x, y + 1)
        const edge = x === box.x0 || y === box.y0 || right || bottom
        if (edge) {
          w.kind[i] = Kind.Border
        } else if (y <= box.y0 + 2) {
          w.kind[i] = Kind.Face
          w.src[i] = faceColumn(box.look, x - box.x0 - 1)
          w.srcRow[i] = y - box.y0 - 1
        } else {
          setFloor(w, i, box, x, y)
        }
      }
    }
  }

  const reserved = new Set<number>()
  carvePassages(w, plan, reserved)

  for (const r of plan.rooms) {
    const box = w.rooms.find((b) => b.id === r.roomId)!
    const pointIds = r.points.map((p) => p.pointId)
    placeLayout(w, box, pointIds, reserved, victimPointId)
    const missing = pointIds.filter((id) => !w.things.some((t) => t.id === id))
    if (missing.length > 0) placeAlongTopWall(w, box, missing, reserved)
    placePeople(
      w,
      box,
      r.people.map((id) => people.find((p) => p.npcId === id)).filter((p): p is Person => !!p),
    )
    closeStaffRows(w)
  }
  buildSolids(w)
  return w
}

function setFloor(w: World, i: number, box: RoomBox, x: number, y: number) {
  w.kind[i] = Kind.Floor
  // 대부분 첫 무늬, 가끔 변형(같은 좌표면 같은 무늬)
  const h = ((x * 73856093) ^ (y * 19349663)) >>> 0
  const variant = h % 7 === 0 ? 1 + (h % 3) : 0
  w.src[i] = box.look.floor[0] + variant
  w.srcRow[i] = box.look.floor[1]
}

function faceColumn(look: RoomLook, i: number): number {
  const sheet = look.wall
  if (look.wallDecor && i % 8 === 4) return sheet.picture
  return sheet.plain[i % sheet.plain.length]
}

/** 이어진 방 사이 벽에 2칸 폭 통로를 낸다. 문은 두지 않고 안쪽 방 바닥을 그대로 잇는다. */
function carvePassages(w: World, plan: PlanView, reserved: Set<number>) {
  const box = (id: string) => w.rooms.find((b) => b.id === id)
  for (const r of plan.rooms) {
    for (const otherId of r.adjacent) {
      if (otherId < r.roomId) continue
      const a = box(r.roomId)
      const b = box(otherId)
      if (!a || !b) continue
      if (a.x1 === b.x0 || b.x1 === a.x0) {
        const [left, right] = a.x1 === b.x0 ? [a, b] : [b, a]
        // 두 방 모두 바닥인 줄 가운데에 2칸
        const lo = Math.max(left.y0, right.y0) + 3
        const hi = Math.min(left.y1, right.y1) - 1
        if (hi - lo < 2) continue
        const y = Math.floor((lo + hi) / 2) - 1
        for (const yy of [y, y + 1]) {
          // 경계 벽은 오른쪽 방의 왼쪽 벽 한 줄
          setFloor(w, at(w, right.x0, yy), right, right.x0, yy)
          reserved.add(at(w, left.x1 - 1, yy))
          reserved.add(at(w, right.x0 + 1, yy))
        }
      } else if (a.y1 === b.y0 || b.y1 === a.y0) {
        const [top, bottom] = a.y1 === b.y0 ? [a, b] : [b, a]
        const lo = Math.max(top.x0, bottom.x0) + 1
        const hi = Math.min(top.x1, bottom.x1) - 1
        if (hi - lo < 2) continue
        const x = Math.floor((lo + hi) / 2) - 1
        for (const xx of [x, x + 1]) {
          // 경계 벽은 아래쪽 방의 윗면 1칸 + 정면 2칸. 아래쪽 방 바닥을 그대로 잇는다
          for (const yy of [bottom.y0, bottom.y0 + 1, bottom.y0 + 2]) setFloor(w, at(w, xx, yy), bottom, xx, yy)
          // 통로 앞뒤는 비워 둔다
          for (const yy of [top.y1 - 2, top.y1 - 1, bottom.y0 + 3, bottom.y0 + 4]) {
            for (const xxx of [xx - 1, xx, xx + 1]) reserved.add(at(w, xxx, yy))
          }
        }
      }
    }
  }
}

function addThing(w: World, t: Thing) {
  w.things.push(t)
  for (let y = t.fy; y < t.fy + t.fh; y++) {
    for (let x = t.fx; x < t.fx + t.fw; x++) w.occupied.set(at(w, x, y), t)
  }
}

function fits(w: World, x: number, y: number, fw: number, fh: number, reserved: Set<number>): boolean {
  for (let yy = y; yy < y + fh; yy++) {
    for (let xx = x; xx < x + fw; xx++) {
      const i = at(w, xx, yy)
      if (!inside(w, xx, yy) || w.kind[i] !== Kind.Floor || w.occupied.has(i) || reserved.has(i)) return false
    }
  }
  return true
}

/** 직원 카운터: 사람을 세운 뒤 맨 위 줄(직원 자리)의 남은 칸을 막는다(탐정이 카운터 안쪽으로 들어가지 않게) */
const staffRows: Thing[] = []

function closeStaffRows(w: World) {
  for (const t of staffRows.splice(0)) {
    const y = t.fy - 1
    for (let x = t.fx; x < t.fx + t.fw; x++) {
      const i = at(w, x, y)
      if (w.kind[i] === Kind.Floor && !w.occupied.has(i)) w.occupied.set(i, t)
    }
  }
}

/** look.ts에 손으로 짠 배치. 이 방의 사건에 없는 조사 지점은 건너뛴다. */
function placeLayout(w: World, box: RoomBox, pointIds: string[], reserved: Set<number>, victimPointId?: string) {
  // 바닥 좌표 (0, 0) = 바닥 왼쪽 위 칸
  const ox = box.x0 + 1
  const oy = box.y0 + 3
  box.look.layout.forEach((place: Place, n) => {
    let p = place
    if (p.point && !pointIds.includes(p.point)) return
    if (p.point && p.point === victimPointId && VICTIM_LOOK[p.point]) {
      p = { ...p, sprite: VICTIM_LOOK[p.point] }
    }
    const x = ox + p.x
    const y = oy + p.y
    if (p.rug) {
      w.rugs.push({ x, y, col: p.rug[0], row: p.rug[1] })
      return
    }
    const size = p.wall ? { w: p.wall.w, h: 2 } : sizeOf(p.sprite)
    if (p.pass) {
      // 지나갈 수 있는 장식: 그리기만 하고 자리를 차지하지 않는다
      const fh = 1
      w.things.push({
        id: `${box.id}_${n}`,
        kind: 'decor',
        sprite: p.sprite,
        room: box.id,
        x,
        y,
        w: size.w,
        h: size.h,
        fx: x,
        fy: y + size.h - fh,
        fw: size.w,
        fh,
      })
      return
    }
    const thing: Thing = {
      solid: !p.wall,
      inset: p.wall ? 0 : insetOf(p.sprite),
      id: p.point ?? `${box.id}_${n}`,
      kind: p.point ? 'point' : 'decor',
      sprite: p.sprite,
      room: box.id,
      x,
      y,
      w: size.w,
      h: size.h,
      fx: x,
      fy: y,
      fw: size.w,
      fh: size.h,
    }
    if (!p.wall) {
      // 바닥에 닿는 부분: 그림이 덮는 바닥 줄 전부. 벽 정면에 걸친 줄과 위쪽의 투명한 줄은 뺀다.
      // 맨 위 줄을 밟게 두면 가구 그림 뒤로 들어가 몸이 가려진다. 직원 카운터(staff)는 맨 위 줄을 직원 자리로 비운다.
      const bottom = y + size.h
      const visible = y + Math.floor((thing.inset ?? 0) / TILE)
      const top = Math.max(p.staff ? y + 1 : visible, oy)
      thing.fy = top
      thing.fh = Math.max(1, bottom - top)
      if (p.staff) {
        thing.staff = true
        staffRows.push(thing)
      }
      if (!fits(w, thing.fx, thing.fy, thing.fw, thing.fh, reserved)) {
        console.warn(`배치가 겹치거나 문을 막는다: ${box.id} ${p.point ?? p.sprite} (${p.x}, ${p.y})`)
      }
    }
    addThing(w, thing)
  })
}

/** 배치에 없는 조사 지점은 위쪽 벽을 따라 빈자리에 둔다. */
function placeAlongTopWall(w: World, box: RoomBox, pointIds: string[], reserved: Set<number>) {
  const floorTop = box.y0 + 3
  for (const id of pointIds) {
    const sprite = DEFAULT_POINT_SPRITE
    const { w: tw, h: th } = sizeOf(sprite)
    const imgTop = th >= 2 ? floorTop - 1 : floorTop
    const fy = Math.max(imgTop, floorTop)
    const fh = imgTop + th - fy
    let placed = false
    for (let row = 0; row < 6 && !placed; row++) {
      for (let x = box.x0 + 1; x < box.x1 - 1 - tw && !placed; x++) {
        if (fits(w, x, fy + row, tw, fh, reserved)) {
          addThing(w, { id, kind: 'point', sprite, room: box.id, x, y: imgTop + row, w: tw, h: th, fx: x, fy: fy + row, fw: tw, fh })
          for (let xx = x; xx < x + tw; xx++) reserved.add(at(w, xx, fy + row + fh))
          placed = true
        }
      }
    }
    if (!placed) console.warn('조사 지점을 놓을 자리가 없다:', id)
  }
}

/** 사람은 look.ts의 자리에, 없으면 방 아래쪽 줄에 고르게 선다. */
function placePeople(w: World, box: RoomBox, people: Person[]) {
  const left = box.x0 + 1
  const span = box.x1 - 1 - left
  const row = box.y1 - 2
  people.forEach((p, n) => {
    const spot = PERSON_SPOT[p.npcId]
    const candidates: [number, number][] = []
    if (spot) candidates.push([box.x0 + 1 + spot[0], box.y0 + 3 + spot[1]])
    const want = left + Math.round(((n + 1) * span) / (people.length + 1))
    for (let d = 0; d < span; d++) {
      for (const x of [want + d, want - d]) for (const y of [row, row - 1, row - 2]) candidates.push([x, y])
    }
    for (const [x, y] of candidates) {
      if (x >= left && x < left + span && w.room[at(w, x, y)] === box.id && free(w, x, y)) {
        addThing(w, {
          id: p.npcId,
          kind: 'person',
          solid: true,
          sprite: personSprite(p.npcId),
          room: box.id,
          x,
          y: y - 1,
          w: 1,
          h: 2,
          fx: x,
          fy: y,
          fw: 1,
          fh: 1,
        })
        return
      }
    }
  })
}

/** 방 가운데에서 가장 가까운 빈 칸 */
export function spawnIn(w: World, roomId: string): { x: number; y: number } {
  const box = w.rooms.find((b) => b.id === roomId) ?? w.rooms[0]
  const cx = Math.floor((box.x0 + box.x1) / 2)
  const cy = Math.floor((box.y0 + 3 + box.y1) / 2)
  for (let d = 0; d < Math.max(w.cols, w.rows); d++) {
    for (let y = cy - d; y <= cy + d; y++) {
      for (let x = cx - d; x <= cx + d; x++) {
        if (w.room[at(w, x, y)] === box.id && free(w, x, y)) return { x, y }
      }
    }
  }
  return { x: cx, y: cy }
}

/** 이 칸에 서 있으면 어느 방인지(벽·문턱은 null) */
export function roomAt(w: World, x: number, y: number): string | null {
  if (!inside(w, x, y)) return null
  return w.kind[at(w, x, y)] === Kind.Floor ? w.room[at(w, x, y)] : null
}

/**
 * 화면 좌표의 칸을 덮는 물건(그림 영역 기준). 사람이 먼저(카운터 뒤에 서서 가구 그림에 몸이 가려도 누를 수 있게),
 * 그다음 앞쪽 물건.
 */
export function thingAt(w: World, x: number, y: number): Thing | null {
  let best: Thing | null = null
  for (const t of w.things) {
    if (t.kind === 'decor') continue
    if (x >= t.x && x < t.x + t.w && y >= t.y && y < t.y + t.h) {
      if (!best || before(t, best)) best = t
    }
  }
  return best
}

/** a를 b보다 먼저 고르는지: 사람이 먼저, 같은 종류면 바닥에 닿는 줄이 앞(아래)인 것 */
function before(a: Thing, b: Thing): boolean {
  const ap = a.kind === 'person'
  const bp = b.kind === 'person'
  if (ap !== bp) return ap
  return a.fy + a.fh > b.fy + b.fh
}

/**
 * 카운터·책상 뒤에 선 사람에게 말을 거는 자리: 사람 바로 아래가 가구면 그 가구 너머 아래 칸(같은 열).
 * 위에서 내려다보는 맵이라 직원은 카운터 위쪽에 서고, 손님은 카운터 아래에서 올려다보며 말을 건다.
 * 가구가 두 줄 깊이(바 카운터)여도 그 너머다. 그 칸에 설 수 없으면 null.
 */
export function acrossCounter(w: World, person: Thing): { x: number; y: number } | null {
  const below = w.occupied.get(at(w, person.fx, person.fy + 1))
  if (!below || below.kind === 'person') return null
  const y = below.fy + below.fh
  return free(w, person.fx, y) ? { x: person.fx, y } : null
}

/** 가구 너머(위쪽, x열)에 선 사람: 카운터 앞에서 올려다볼 때 말을 걸 사람. 없으면 null */
export function personBehind(w: World, furniture: Thing, x: number): Thing | null {
  const t = w.occupied.get(at(w, x, furniture.fy - 1))
  return t?.kind === 'person' ? t : null
}

/** BFS로 목표 칸들 중 가장 가까운 곳까지의 경로(시작 칸 제외). 못 가면 null. */
export function findPath(w: World, from: { x: number; y: number }, goals: Set<number>): { x: number; y: number }[] | null {
  const start = at(w, from.x, from.y)
  if (goals.has(start)) return []
  const prev = new Int32Array(w.cols * w.rows).fill(-2)
  prev[start] = -1
  const queue = [start]
  for (let q = 0; q < queue.length; q++) {
    const i = queue[q]
    const x = i % w.cols
    const y = (i - x) / w.cols
    for (const [dx, dy] of [
      [0, 1],
      [0, -1],
      [1, 0],
      [-1, 0],
    ]) {
      const nx = x + dx
      const ny = y + dy
      if (!free(w, nx, ny)) continue
      const n = at(w, nx, ny)
      if (prev[n] !== -2) continue
      prev[n] = i
      if (goals.has(n)) {
        const path: { x: number; y: number }[] = []
        for (let c = n; c !== start; c = prev[c]) path.push({ x: c % w.cols, y: Math.floor(c / w.cols) })
        return path.reverse()
      }
      queue.push(n)
    }
  }
  return null
}

/** 물건 바로 옆의 설 수 있는 칸들 */
export function approachTiles(w: World, t: Thing): Set<number> {
  const out = new Set<number>()
  for (let y = t.fy - 1; y <= t.fy + t.fh; y++) {
    for (let x = t.fx - 1; x <= t.fx + t.fw; x++) {
      const side = (x === t.fx - 1 || x === t.fx + t.fw) !== (y === t.fy - 1 || y === t.fy + t.fh)
      if (side && free(w, x, y)) out.add(at(w, x, y))
    }
  }
  return out
}

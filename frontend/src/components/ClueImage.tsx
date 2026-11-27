import { useEffect, useRef } from 'react'
import type { Note } from '../types'
import { image, preload } from '../world/assets'
import { FLOOR_SHEET, personSprite, pointLook } from '../world/look'
import { Face } from './Face'

const TILE = 16

/**
 * 단서 그림 칸. 작은 칸(48px: 고르기 창의 그림 칸·첨부)은 얼굴 3배, 큰 칸(64px: 수첩·조사 결과)은 4배,
 * 아주 큰 칸(96px: 고르기 창의 자세히)은 6배. 자리 그림은 칸 안에 소품이 통째로 들어가는 가장 큰 정수배
 * (1~3배, 아주 큰 칸은 4배까지)로 그린다.
 */
export type ClueImageSize = 'small' | 'large' | 'xl'

const BOX: Record<ClueImageSize, number> = { small: 48, large: 64, xl: 96 }

/** 단서 그림: 조사 지점에서 얻은 물증은 그 자리(방 바닥 위의 소품), 대화·감정·자백은 그 말을 한 사람의 얼굴 */
export function ClueImage({
  note,
  victimPointId,
  size = 'small',
}: {
  note: Note
  victimPointId?: string
  size?: ClueImageSize
}) {
  if (note.sourceType === 'POINT' && note.pointId) {
    return <PointImage pointId={note.pointId} victimPointId={victimPointId} box={BOX[size]} />
  }
  if (note.npcId) return <Face sprite={personSprite(note.npcId)} size={size} />
  return <div className={`clue-image ${size}`} aria-hidden="true" />
}

/** 조사 지점 그림: 그 방 바닥을 깔고 소품을 가운데에. 벽에 붙은 지점(그림 없는 난간 등)은 그 방 벽 정면을 그린다. */
/** 그림에서 투명하지 않은 부분의 상자(읽을 수 없으면 그림 전체) */
function opaqueBox(img: HTMLImageElement): { x: number; y: number; w: number; h: number } {
  const all = { x: 0, y: 0, w: img.naturalWidth, h: img.naturalHeight }
  try {
    const c = document.createElement('canvas')
    c.width = all.w
    c.height = all.h
    const g = c.getContext('2d')
    if (!g) return all
    g.drawImage(img, 0, 0)
    const data = g.getImageData(0, 0, all.w, all.h).data
    let x0 = all.w
    let y0 = all.h
    let x1 = -1
    let y1 = -1
    for (let y = 0; y < all.h; y++) {
      for (let x = 0; x < all.w; x++) {
        if (data[(y * all.w + x) * 4 + 3] === 0) continue
        if (x < x0) x0 = x
        if (x > x1) x1 = x
        if (y < y0) y0 = y
        if (y > y1) y1 = y
      }
    }
    return x1 < 0 ? all : { x: x0, y: y0, w: x1 - x0 + 1, h: y1 - y0 + 1 }
  } catch {
    return all
  }
}

function PointImage({ pointId, victimPointId, box }: { pointId: string; victimPointId?: string; box: number }) {
  const ref = useRef<HTMLCanvasElement>(null)

  useEffect(() => {
    const canvas = ref.current
    const ctx = canvas?.getContext('2d')
    if (!canvas || !ctx) return
    const { room, place } = pointLook(pointId, victimPointId)
    const keys = [FLOOR_SHEET, room.wall.key, ...(place.sprite ? [place.sprite] : [])]
    let alive = true
    preload(keys).then(() => {
      if (!alive) return
      const dpr = window.devicePixelRatio || 1
      canvas.width = box * dpr
      canvas.height = box * dpr
      ctx.imageSmoothingEnabled = false
      const sprite = place.sprite ? image(place.sprite) : null
      // 위쪽을 비워 둔 소품(의자를 밀어 넣은 책상 등)은 그린 부분만 잘라 크게 보인다
      const box0 = sprite ? opaqueBox(sprite) : null
      const wallCols = place.wall?.w ?? 0
      const w = box0 ? box0.w : wallCols * TILE
      const h = box0 ? box0.h : 2 * TILE
      const zoom = Math.max(1, Math.min(box >= 96 ? 4 : 3, Math.floor(box / Math.max(w, h, 1))))
      const scale = zoom * dpr
      ctx.setTransform(scale, 0, 0, scale, 0, 0)
      const span = box / zoom
      // 바닥(맵과 같은 무늬)
      const floors = image(FLOOR_SHEET)
      if (floors) {
        for (let y = 0; y < span; y += TILE) {
          for (let x = 0; x < span; x += TILE) {
            ctx.drawImage(floors, room.floor[0] * TILE, room.floor[1] * TILE, TILE, TILE, x, y, TILE, TILE)
          }
        }
      } else {
        ctx.fillStyle = '#3d2e23'
        ctx.fillRect(0, 0, span, span)
      }
      const ox = Math.round((span - w) / 2)
      const oy = Math.round((span - h) / 2)
      if (sprite && box0) {
        ctx.drawImage(sprite, box0.x, box0.y, box0.w, box0.h, ox, oy, box0.w, box0.h)
      } else {
        const wall = image(room.wall.key)
        for (let i = 0; i < wallCols && wall; i++) {
          const col = room.wall.plain[i % room.wall.plain.length]
          for (let row = 0; row < 2; row++) {
            ctx.drawImage(wall, col * TILE, row * TILE, TILE, TILE, ox + i * TILE, oy + row * TILE, TILE, TILE)
          }
        }
      }
    })
    return () => {
      alive = false
    }
  }, [pointId, victimPointId, box])

  return <canvas ref={ref} className="clue-image" style={{ width: box, height: box }} aria-hidden="true" />
}

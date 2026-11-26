import { type ReactNode, useEffect, useRef } from 'react'
import { image, preload } from '../world/assets'
import { FLOOR_SHEET, type HowtoScene as Scene, PIXEL_FONT } from '../world/look'

const TILE = 16
const COLS = 8
const ROWS = 3
/** 화면에서 2배(맵 1픽셀 = 2px). 정수배라야 픽셀이 번지지 않는다. */
const ZOOM = 2

interface Props {
  scene: Scene
  /** 그림을 읽어 줄 설명 */
  label: string
  /** 그림 위에 겹칠 화면 조각(키, 버튼, 표시) */
  children?: ReactNode
}

/**
 * 소개 화면 "조사 방법"의 그림: 맵과 같은 벽·바닥 타일, 소품, 인물 동작으로 작은 장면을 그린다.
 * 구매 에셋은 저장소에 넣을 수 없어 스크린샷 대신 화면에서 직접 그린다. 움직임 줄이기 설정이면 멈춘 그림.
 */
export function HowtoScene({ scene, label, children }: Props) {
  const ref = useRef<HTMLCanvasElement>(null)

  useEffect(() => {
    const canvas = ref.current
    const ctx = canvas?.getContext('2d')
    if (!canvas || !ctx) return
    const still = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    const keys = [FLOOR_SHEET, scene.wall.key, ...scene.props.map((p) => p.sprite), ...scene.actors.map((a) => a.anim)]
    let timer = 0
    let alive = true

    function draw(now: number) {
      if (!canvas || !ctx) return
      const scale = ZOOM * (window.devicePixelRatio || 1)
      const w = Math.round(COLS * TILE * scale)
      const h = Math.round(ROWS * TILE * scale)
      if (canvas.width !== w || canvas.height !== h) {
        canvas.width = w
        canvas.height = h
      }
      ctx.setTransform(scale, 0, 0, scale, 0, 0)
      ctx.imageSmoothingEnabled = false
      ctx.fillStyle = '#100b08'
      ctx.fillRect(0, 0, COLS * TILE, ROWS * TILE)

      // 위 두 줄은 벽 정면, 아래 한 줄은 바닥
      const wall = image(scene.wall.key)
      const floors = image(FLOOR_SHEET)
      for (let x = 0; x < COLS; x++) {
        const col = scene.wall.plain[x % scene.wall.plain.length]
        for (let row = 0; row < 2; row++) {
          if (wall) ctx.drawImage(wall, col * TILE, row * TILE, TILE, TILE, x * TILE, row * TILE, TILE, TILE)
        }
        if (floors) {
          ctx.drawImage(floors, scene.floor[0] * TILE, scene.floor[1] * TILE, TILE, TILE, x * TILE, 2 * TILE, TILE, TILE)
        }
      }

      for (const p of scene.props) {
        const img = image(p.sprite)
        if (img) ctx.drawImage(img, Math.round(p.x * TILE), Math.round(p.y * TILE))
      }

      for (const a of scene.actors) {
        const img = image(a.anim)
        if (!img) continue
        const frames = Math.max(1, Math.floor(img.width / TILE))
        const frame = still ? 0 : Math.floor(now / (a.ms ?? 260)) % frames
        ctx.drawImage(img, frame * TILE, 0, TILE, 32, Math.round(a.x * TILE), Math.round(a.y * TILE), TILE, 32)
      }

      // 맵과 같은 머리 위 ? 표시
      if (scene.marker !== undefined) {
        const p = scene.props[scene.marker]
        const img = image(p.sprite)
        const cx = Math.round(p.x * TILE + (img ? img.width : TILE) / 2)
        const bob = still ? 0 : Math.round(Math.sin(now / 250))
        const top = Math.round(p.y * TILE) - 11 + bob
        ctx.fillStyle = '#1d150f'
        ctx.fillRect(cx - 5, top - 1, 10, 11)
        ctx.fillStyle = '#f1e9dc'
        ctx.fillRect(cx - 4, top, 8, 9)
        ctx.fillStyle = '#1d150f'
        ctx.font = PIXEL_FONT
        ctx.textAlign = 'left'
        ctx.textBaseline = 'alphabetic'
        ctx.fillText('?', cx - 2, top + 8)
      }
    }

    const font = document.fonts.load(PIXEL_FONT).catch(() => [])
    Promise.all([preload(keys), font]).then(() => {
      if (!alive) return
      draw(performance.now())
      if (!still) timer = window.setInterval(() => draw(performance.now()), 60)
    })
    return () => {
      alive = false
      window.clearInterval(timer)
    }
  }, [scene])

  return (
    <div className="scene" role="img" aria-label={label}>
      <canvas ref={ref} />
      {children}
    </div>
  )
}

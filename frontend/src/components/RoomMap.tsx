import type { PlanView } from '../types'

/** 평면도 한 칸의 크기(px). 12×9칸 배가 36×27px이 된다 */
const CELL = 3

/** 배 평면도 축소판: 방마다 칸을 그리고 그 방만 밝힌다(물증이 나온 곳). 이름은 옆 글이 맡는다 */
export function RoomMap({ plan, roomId }: { plan: PlanView; roomId: string }) {
  const w = plan.cols * CELL
  const h = plan.rows * CELL
  return (
    <svg className="room-map" width={w} height={h} viewBox={`0 0 ${w} ${h}`} aria-hidden="true" shapeRendering="crispEdges">
      {plan.rooms.map((r) => (
        <rect
          key={r.roomId}
          className={r.roomId === roomId ? 'on' : undefined}
          x={r.x * CELL}
          y={r.y * CELL}
          width={r.w * CELL - 1}
          height={r.h * CELL - 1}
        />
      ))}
    </svg>
  )
}

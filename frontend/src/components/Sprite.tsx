import type { CSSProperties } from 'react'
import { ASSET_URL } from '../world/assets'

/**
 * 걷기 스프라이트(16×32, 4프레임)를 크게 그리고 맵과 같은 속도(한 프레임 260ms)로 제자리 동작을 돌린다.
 * 배율은 CSS의 --sx(정수)로 정한다. 에셋 없이 클론했으면 그리지 않는다.
 */
export function Sprite({ sprite }: { sprite: string }) {
  const url = ASSET_URL[`${sprite}/idle_down`]
  if (!url) return null
  const style: CSSProperties = { backgroundImage: `url("${url}")` }
  return <div className="sprite" aria-hidden="true" style={style} />
}

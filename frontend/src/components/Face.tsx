import { ASSET_URL } from '../world/assets'

/**
 * 인물의 얼굴: 걷기 스프라이트(16×32)의 머리 부분을 크게 잘라 보여 준다. 초상화 에셋은 없다.
 * 대화창은 4배(64px), 목록 속 작은 얼굴은 3배(48px).
 */
export function Face({ sprite, small }: { sprite: string; small?: boolean }) {
  const url = ASSET_URL[`${sprite}/idle_down`]
  return (
    <div
      className={small ? 'face small' : 'face'}
      aria-hidden="true"
      style={url ? { backgroundImage: `url("${url}")` } : undefined}
    />
  )
}

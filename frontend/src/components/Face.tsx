import { ASSET_URL } from '../world/assets'

/** 6배(96px, 단서 고르기 창의 자세히), 4배(64px, 대화창·대결 머리), 3배(48px, 목록), 2배(32px, 결과 타임라인) */
export type FaceSize = 'xl' | 'large' | 'small' | 'tiny'

/** 인물의 얼굴: 걷기 스프라이트(16×32)의 머리 부분을 정수배로 잘라 보여 준다. 초상화 에셋은 없다. */
export function Face({ sprite, size = 'large' }: { sprite: string; size?: FaceSize }) {
  const url = ASSET_URL[`${sprite}/idle_down`]
  return (
    <div
      className={size === 'large' ? 'face' : `face ${size}`}
      aria-hidden="true"
      style={url ? { backgroundImage: `url("${url}")` } : undefined}
    />
  )
}

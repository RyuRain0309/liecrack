import { ASSET_URL } from '../world/assets'

/** 대화창의 얼굴: 걷기 스프라이트(16×32)의 머리 부분을 크게 잘라 보여 준다. 초상화 에셋은 없다. */
export function Face({ sprite }: { sprite: string }) {
  const url = ASSET_URL[`${sprite}/idle_down`]
  return (
    <div
      className="face"
      aria-hidden="true"
      style={url ? { backgroundImage: `url("${url}")` } : undefined}
    />
  )
}

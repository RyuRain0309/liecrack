import type { Ending } from './types'

/** 판정 한 줄: 결과 화면 맨 위, 메인 화면의 끝난 사건 */
export const HEADLINE: Record<Ending, string> = {
  SOLVED: '사건 해결',
  WRONG_CULPRIT: '엉뚱한 사람을 지목했다',
  CREDIBILITY_LOST: '수사에서 빠졌다',
}

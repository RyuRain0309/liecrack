/**
 * 키보드. 한글 입력 상태에서도 같은 키로 동작하도록 글자(e.key) 대신 키 위치(e.code)로 받는다.
 */

/** 확인 키: 맵에서는 바라보는 것을 조사하거나 말을 걸고, 조사 결과 창·도움말에서는 다음 장으로 넘기거나 닫는다 */
export const CONFIRM_KEYS = new Set(['Space', 'Enter', 'NumpadEnter', 'KeyZ'])

/** 게임 단축키로 받지 않는 입력: 입력칸에 글을 쓰는 중(한글 조합 중 포함)이거나 Ctrl·Cmd·Alt와 함께 누른 키 */
export function ignoreKey(e: KeyboardEvent): boolean {
  if (e.isComposing || e.ctrlKey || e.metaKey || e.altKey) return true
  const t = e.target as HTMLElement | null
  if (!t) return false
  return t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.tagName === 'SELECT' || t.isContentEditable
}

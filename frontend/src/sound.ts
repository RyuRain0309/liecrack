/**
 * 효과음: Kenney Interface Sounds와 RPG Audio(둘 다 CC0, 저장소 루트 assets/, 커밋하지 않는다).
 * Vite가 빌드에 복사하도록 파일마다 new URL 리터럴로 적는다. 크기와 끄기는 브라우저에 기억한다.
 */
const URLS = {
  /** 버튼을 누를 때 */
  tap: new URL('../../assets/Kenney_Interface_Sounds/click_002.ogg', import.meta.url).href,
  /** 대사·조사 결과를 한 장 넘길 때 */
  next: new URL('../../assets/Kenney_Interface_Sounds/tick_001.ogg', import.meta.url).href,
  /** 새 단서를 수첩에 적을 때 */
  clue: new URL('../../assets/Kenney_Interface_Sounds/confirmation_002.ogg', import.meta.url).href,
  /** 모순·반론을 깼을 때 */
  broken: new URL('../../assets/Kenney_Interface_Sounds/confirmation_004.ogg', import.meta.url).href,
  /** 헛짚었을 때(신뢰도 -1) */
  miss: new URL('../../assets/Kenney_Interface_Sounds/error_006.ogg', import.meta.url).href,
  /** 범인을 지목하는 순간 */
  accuse: new URL('../../assets/Kenney_Interface_Sounds/bong_001.ogg', import.meta.url).href,
  /** 수첩: 종이 책을 펴고 덮고 넘기는 소리 */
  notebookOpen: new URL('../../assets/Kenney_RPG_Audio/bookOpen.ogg', import.meta.url).href,
  notebookClose: new URL('../../assets/Kenney_RPG_Audio/bookClose.ogg', import.meta.url).href,
  page: new URL('../../assets/Kenney_RPG_Audio/bookFlip2.ogg', import.meta.url).href,
  /** 도움말 같은 창을 열고 닫을 때 */
  open: new URL('../../assets/Kenney_Interface_Sounds/open_002.ogg', import.meta.url).href,
  close: new URL('../../assets/Kenney_Interface_Sounds/close_002.ogg', import.meta.url).href,
  /** 범인 지목 전환 화면 */
  card: new URL('../../assets/Kenney_Interface_Sounds/maximize_008.ogg', import.meta.url).href,
  /** 상대가 대답했을 때 */
  reply: new URL('../../assets/Kenney_Interface_Sounds/drop_002.ogg', import.meta.url).href,
  /** 사건 해결 / 신뢰를 잃었다 */
  solved: new URL('../../assets/Kenney_Interface_Sounds/confirmation_003.ogg', import.meta.url).href,
  fail: new URL('../../assets/Kenney_Interface_Sounds/error_008.ogg', import.meta.url).href,
  /** 소리 켜기, 크기 맞춰 보기 */
  toggle: new URL('../../assets/Kenney_Interface_Sounds/toggle_001.ogg', import.meta.url).href,
} as const

export type Sound = keyof typeof URLS

const MUTE_KEY = 'honest-investigator.muted'
const VOLUME_KEY = 'honest-investigator.volume'
/** 크기 0~100. 기본은 조금 작게 */
const DEFAULT_VOLUME = 50
const cache = new Map<Sound, HTMLAudioElement>()

function load(name: Sound): HTMLAudioElement {
  let a = cache.get(name)
  if (!a) {
    a = new Audio(URLS[name])
    a.preload = 'auto'
    cache.set(name, a)
  }
  return a
}

export function isMuted(): boolean {
  try {
    return localStorage.getItem(MUTE_KEY) === '1'
  } catch {
    return false
  }
}

export function getVolume(): number {
  try {
    const v = Number(localStorage.getItem(VOLUME_KEY))
    return localStorage.getItem(VOLUME_KEY) !== null && Number.isFinite(v) ? Math.min(100, Math.max(0, v)) : DEFAULT_VOLUME
  } catch {
    return DEFAULT_VOLUME
  }
}

export function setVolume(volume: number) {
  try {
    localStorage.setItem(VOLUME_KEY, String(Math.round(volume)))
  } catch {
    // 저장소를 못 써도 이번 화면에서는 따른다
  }
}

export function setMuted(muted: boolean) {
  try {
    if (muted) localStorage.setItem(MUTE_KEY, '1')
    else localStorage.removeItem(MUTE_KEY)
  } catch {
    // 저장소를 못 써도 이번 화면에서는 따른다
  }
  if (!muted) play('toggle')
}

/** 같은 소리가 겹쳐도 앞 소리를 끊지 않게 복제해서 튼다. 브라우저가 막으면(첫 입력 전) 조용히 넘어간다 */
export function play(name: Sound) {
  if (isMuted()) return
  const volume = getVolume()
  if (volume <= 0) return
  const a = load(name).cloneNode() as HTMLAudioElement
  a.volume = volume / 100
  void a.play().catch(() => {})
}

/** 처음 쓰기 전에 미리 불러 둔다 */
export function preloadSounds() {
  for (const name of Object.keys(URLS) as Sound[]) load(name)
}

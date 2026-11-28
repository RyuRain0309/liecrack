/**
 * 소리: 효과음은 Kenney Interface Sounds(CC0)와 수첩 소리(scripts/make-sounds.sh가 CC0 원본에서 만든 assets/Custom/sound).
 * 저장소 루트 assets/에 있고 커밋하지 않는다. Vite가 빌드에 복사하도록 파일마다 new URL 리터럴로 적는다.
 *
 * 크기는 채널로 나눈다: 전체(master) × 갈래(효과음 sfx, 배경 음악 bgm). 채널마다 크기(0~100)와 끄기를 브라우저에 기억한다.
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
  /** 수첩: 펴면 책장 넘김, 칸을 옮기면 가벼운 넘김, 덮으면 표지 닫힘 */
  notebookOpen: new URL('../../assets/Custom/sound/notebook_open.mp3', import.meta.url).href,
  notebookClose: new URL('../../assets/Custom/sound/notebook_close.mp3', import.meta.url).href,
  page: new URL('../../assets/Custom/sound/notebook_page.mp3', import.meta.url).href,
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

export type Channel = 'master' | 'sfx' | 'bgm'

/** 소리 설정 창에 보이는 채널(위에서부터). 배경 음악을 넣으면 { id: 'bgm', label: '배경 음악' }을 더한다 */
export const CHANNELS: { id: Channel; label: string }[] = [
  { id: 'master', label: '전체' },
  { id: 'sfx', label: '효과음' },
]

export interface ChannelSetting {
  /** 0~100 */
  volume: number
  muted: boolean
}

export type SoundSettings = Record<Channel, ChannelSetting>

const KEY = 'honest-investigator.sound'
const DEFAULTS: SoundSettings = {
  master: { volume: 80, muted: false },
  sfx: { volume: 60, muted: false },
  bgm: { volume: 50, muted: false },
}
const cache = new Map<Sound, HTMLAudioElement>()
const listeners = new Set<(s: SoundSettings) => void>()
let settings = read()

function read(): SoundSettings {
  try {
    const saved = JSON.parse(localStorage.getItem(KEY) ?? '{}') as Partial<Record<Channel, Partial<ChannelSetting>>>
    const pick = (c: Channel): ChannelSetting => {
      const v = Number(saved[c]?.volume)
      return {
        volume: Number.isFinite(v) && saved[c]?.volume !== undefined ? Math.min(100, Math.max(0, v)) : DEFAULTS[c].volume,
        muted: saved[c]?.muted === true,
      }
    }
    return { master: pick('master'), sfx: pick('sfx'), bgm: pick('bgm') }
  } catch {
    return DEFAULTS
  }
}

function load(name: Sound): HTMLAudioElement {
  let a = cache.get(name)
  if (!a) {
    a = new Audio(URLS[name])
    a.preload = 'auto'
    cache.set(name, a)
  }
  return a
}

export function getSoundSettings(): SoundSettings {
  return settings
}

/** 한 채널을 바꾸고 기억한다. 배경 음악처럼 계속 나는 소리는 subscribe로 받아 크기를 맞춘다 */
export function updateChannel(channel: Channel, change: Partial<ChannelSetting>) {
  settings = { ...settings, [channel]: { ...settings[channel], ...change } }
  try {
    localStorage.setItem(KEY, JSON.stringify(settings))
  } catch {
    // 저장소를 못 써도 이번 화면에서는 따른다
  }
  for (const f of listeners) f(settings)
}

export function subscribe(f: (s: SoundSettings) => void): () => void {
  listeners.add(f)
  return () => listeners.delete(f)
}

/** 실제로 나는 크기(0~1): 전체 × 갈래. 어느 쪽이든 끄면 0 */
export function gain(channel: Exclude<Channel, 'master'>): number {
  const m = settings.master
  const c = settings[channel]
  if (m.muted || c.muted) return 0
  return (m.volume / 100) * (c.volume / 100)
}

/** 같은 소리가 겹쳐도 앞 소리를 끊지 않게 복제해서 튼다. 브라우저가 막으면(첫 입력 전) 조용히 넘어간다 */
export function play(name: Sound) {
  const volume = gain('sfx')
  if (volume <= 0) return
  const a = load(name).cloneNode() as HTMLAudioElement
  a.volume = volume
  void a.play().catch(() => {})
}

/** 처음 쓰기 전에 미리 불러 둔다 */
export function preloadSounds() {
  for (const name of Object.keys(URLS) as Sound[]) load(name)
}

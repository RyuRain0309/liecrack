import { useEffect, useId, useRef, useState } from 'react'
import { getVolume, isMuted, play, setMuted, setVolume } from '../sound'

/**
 * 위쪽 줄의 "소리 설정": 누르면 바로 아래에 작은 창이 뜬다(크기 조절, 끄기). 바깥을 누르거나 Esc로 닫는다.
 * 크기는 손을 뗄 때 한 번 들려 준다.
 */
export function SoundSettings() {
  const [open, setOpen] = useState(false)
  const [volume, setVolumeState] = useState(getVolume)
  const [muted, setMutedState] = useState(isMuted)
  const wrapRef = useRef<HTMLSpanElement>(null)
  const panelId = useId()

  useEffect(() => {
    if (!open) return
    function onDown(e: PointerEvent) {
      if (!wrapRef.current?.contains(e.target as Node)) setOpen(false)
    }
    function onKey(e: KeyboardEvent) {
      if (e.key !== 'Escape') return
      // 뒤의 창(수첩 등)까지 닫지 않게 여기서 멈춘다
      e.stopImmediatePropagation()
      setOpen(false)
    }
    document.addEventListener('pointerdown', onDown)
    window.addEventListener('keydown', onKey, true)
    return () => {
      document.removeEventListener('pointerdown', onDown)
      window.removeEventListener('keydown', onKey, true)
    }
  }, [open])

  function changeVolume(v: number) {
    setVolumeState(v)
    setVolume(v)
    if (v > 0 && muted) {
      setMuted(false)
      setMutedState(false)
    }
  }

  function toggleMute() {
    setMuted(!muted)
    setMutedState(!muted)
  }

  return (
    <span className="sound-settings" ref={wrapRef}>
      <button className="link" aria-expanded={open} aria-controls={panelId} onClick={() => setOpen((o) => !o)}>
        소리 설정
      </button>
      {open && (
        <div className="sound-panel" id={panelId} role="dialog" aria-label="소리 설정">
          <label className="sound-row">
            <span>크기</span>
            <input
              type="range"
              min={0}
              max={100}
              step={5}
              value={muted ? 0 : volume}
              onChange={(e) => changeVolume(Number(e.target.value))}
              onPointerUp={() => play('toggle')}
              onKeyUp={(e) => {
                if (e.key.startsWith('Arrow')) play('toggle')
              }}
            />
            <span className="sound-value">{muted ? 0 : volume}</span>
          </label>
          <button className="btn" data-sfx aria-pressed={muted} onClick={toggleMute}>
            {muted ? '소리 켜기' : '소리 끄기'}
          </button>
        </div>
      )}
    </span>
  )
}

import { useEffect, useRef, useState } from 'react'
import { CHANNELS, getSoundSettings, play, subscribe, updateChannel, type Channel } from '../sound'

/**
 * 위쪽 줄의 "소리 설정" 단추와, 누르면 화면 가운데 뜨는 소리 설정 창.
 * 채널(전체, 효과음, 나중에 배경 음악)마다 크기 막대와 끄기 단추가 한 줄씩 있다.
 * 바깥(어두운 바탕)을 누르거나 Esc로 닫는다. Esc는 뒤의 창(수첩 등)까지 닫지 않는다.
 */
export function SoundSettings() {
  const [open, setOpen] = useState(false)
  return (
    <>
      <button className="link" aria-haspopup="dialog" onClick={() => setOpen(true)}>
        소리 설정
      </button>
      {open && <SoundDialog onClose={() => setOpen(false)} />}
    </>
  )
}

function SoundDialog({ onClose }: { onClose: () => void }) {
  const [settings, setSettings] = useState(getSoundSettings)
  const closeRef = useRef<HTMLButtonElement>(null)

  useEffect(() => subscribe(setSettings), [])

  useEffect(() => {
    closeRef.current?.focus()
    function onKey(e: KeyboardEvent) {
      if (e.key !== 'Escape') return
      e.stopImmediatePropagation()
      e.preventDefault()
      onClose()
    }
    window.addEventListener('keydown', onKey, true)
    return () => window.removeEventListener('keydown', onKey, true)
  }, [onClose])

  return (
    <div
      className="modal-backdrop"
      onPointerDown={(e) => {
        if (e.target === e.currentTarget) onClose()
      }}
    >
      <section className="sound-dialog" role="dialog" aria-modal="true" aria-labelledby="sound-dialog-title">
        <div className="overlay-head">
          <h2 id="sound-dialog-title">소리 설정</h2>
          <button className="btn" ref={closeRef} onClick={onClose}>
            닫기 <kbd>Esc</kbd>
          </button>
        </div>
        <div className="sound-rows">
          {CHANNELS.map((c) => (
            <ChannelRow key={c.id} id={c.id} label={c.label} volume={settings[c.id].volume} muted={settings[c.id].muted} />
          ))}
        </div>
      </section>
    </div>
  )
}

function ChannelRow({ id, label, volume, muted }: { id: Channel; label: string; volume: number; muted: boolean }) {
  const inputId = `sound-${id}`
  // 막대에서 손을 떼면 바뀐 크기로 한 번 들려 준다(효과음으로)
  const preview = () => play('toggle')
  return (
    <div className={muted ? 'sound-row off' : 'sound-row'}>
      <label htmlFor={inputId}>{label}</label>
      <input
        id={inputId}
        type="range"
        min={0}
        max={100}
        step={5}
        value={volume}
        disabled={muted}
        onChange={(e) => updateChannel(id, { volume: Number(e.target.value) })}
        onPointerUp={preview}
        onKeyUp={(e) => {
          if (e.key.startsWith('Arrow')) preview()
        }}
      />
      <span className="sound-value" aria-hidden="true">
        {muted ? '꺼짐' : volume}
      </span>
      <button
        className="btn"
        data-sfx
        aria-pressed={muted}
        aria-label={`${label} ${muted ? '켜기' : '끄기'}`}
        onClick={() => {
          updateChannel(id, { muted: !muted })
          if (muted) preview()
        }}
      >
        {muted ? '켜기' : '끄기'}
      </button>
    </div>
  )
}

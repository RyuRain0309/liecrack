import { type ReactNode, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { CONFIRM_KEYS, ignoreKey } from '../keys'
import { HOWTO_SCENES, type HowtoScene as Scene, PIXEL_FONT } from '../world/look'
import { HowtoScene } from './HowtoScene'

interface Step {
  title: string
  scene: Scene
  /** 그림을 읽어 줄 설명 */
  label: string
  /** 그림 위에 겹칠 화면 조각 */
  overlay: ReactNode
  text: ReactNode
}

/**
 * 한 판의 순서대로 여섯 단계. 단계마다 한두 문장으로 꼭 알아야 하는 것만 쓴다.
 * 키·버튼처럼 화면에 보이는 것, 자기소개처럼 저절로 알게 되는 것은 쓰지 않는다.
 */
function steps(aiEnabled: boolean): Step[] {
  return [
    {
      title: '조사',
      scene: HOWTO_SCENES.investigate,
      label: '탐정이 ?가 뜬 괘종시계 앞에서 Space를 누르는 그림',
      overlay: <kbd className="scene-key">Space</kbd>,
      text: (
        <>
          <MapMark />가 뜬 곳 앞에 서서 <kbd>Space</kbd>를 누르면 살펴볼 수 있어요. 먼저 시신부터 확인해 보세요.
        </>
      ),
    },
    {
      title: '다시 보기',
      scene: HOWTO_SCENES.revisit,
      label: '이미 조사한 책상을 다시 살피자 새 단서가 나오는 그림',
      overlay: <span className="scene-chip">새 단서</span>,
      text: <>새로 알게 된 게 있으면 이미 본 곳도 다시 살펴보세요. 처음엔 못 보던 단서가 나오기도 해요.</>,
    },
    {
      title: '대화',
      scene: HOWTO_SCENES.talk,
      label: '탐정이 모자를 들어 인사하자 처음 보는 사람이 자기를 소개하는 그림',
      overlay: <span className="scene-chip">누구신가요?</span>,
      text: (
        <>
          사람에게 말을 걸면 {aiEnabled ? '추천 질문을 누르거나 하고 싶은 말을 직접 써서' : '추천 질문을 눌러'} 물어볼 수
          있어요. 수첩의 단서를 첨부하면 그걸 보여 주며 물어봐요.
        </>
      ),
    },
    {
      title: '감정',
      scene: HOWTO_SCENES.analyze,
      label: '탐정이 의무실에서 선상 의사에게 감정을 맡기는 그림',
      overlay: <span className="scene-chip">감정 의뢰</span>,
      text: <>승무원에게 단서를 첨부해 보내면 감정해 줘요. 어디부터 봐야 할지 막막하면 승무원에게 조언을 구해 보세요.</>,
    },
    {
      title: '모순 지적',
      scene: HOWTO_SCENES.contradict,
      label: '탐정이 용의자를 가리키며 모순을 지적하는 그림',
      overlay: <span className="scene-chip">모순 지적</span>,
      text: (
        <>
          누군가의 말과 맞지 않는 증거를 찾았다면, 그 사람에게 증거를 첨부하고 할 말을 써서 [모순 지적]으로 보내세요. 틀리면
          신뢰도가 1 깎이고, 다 잃으면 더 이상 수사를 진행할 수 없게 돼요.
        </>
      ),
    },
    {
      title: '범인 지목',
      scene: HOWTO_SCENES.accuse,
      label: '탐정이 범인을 가리키자 범인이 움찔하는 그림',
      overlay: <span className="scene-mark">반론을 깼다</span>,
      text: (
        <>
          범인 지목을 누르면 모두가 로비에 모여요. 범인 앞에서 지목하고, 반론마다 맞는 단서를 첨부해 반박하세요. 범인이
          아니라면 어떤 증거로도 반론이 깨지지 않아요.
        </>
      ),
    },
  ]
}

/**
 * 맵에서 조사할 곳 위에 뜨는 ? 표시 그대로: 맵과 같은 코드로 10×11 픽셀을 그려 2배로 보인다(도트가 흐려지지 않게).
 */
function MapMark() {
  const ref = useRef<HTMLCanvasElement>(null)
  useEffect(() => {
    let alive = true
    const draw = () => {
      const ctx = ref.current?.getContext('2d')
      if (!alive || !ctx) return
      ctx.clearRect(0, 0, 10, 11)
      ctx.fillStyle = '#1d150f'
      ctx.fillRect(0, 0, 10, 11)
      ctx.fillStyle = '#f1e9dc'
      ctx.fillRect(1, 1, 8, 9)
      ctx.fillStyle = '#1d150f'
      ctx.font = PIXEL_FONT
      ctx.textAlign = 'left'
      ctx.textBaseline = 'alphabetic'
      ctx.fillText('?', 3, 9)
    }
    draw()
    document.fonts.load(PIXEL_FONT).then(draw, draw)
    return () => {
      alive = false
    }
  }, [])
  return <canvas ref={ref} className="map-mark" width={10} height={11} role="img" aria-label="? 표시" />
}

interface Props {
  aiEnabled: boolean
  /** 마지막 단계에서 닫고 조사를 이어 간다 */
  onClose: () => void
}

/**
 * 조사 방법: 한 단계씩 크게 보여 주고 이전·다음(←/→ 키)으로 넘긴다. 위의 단계 칸을 누르면 바로 간다.
 * 그림은 창 크기에 맞춰 맵 1픽셀 = 2~6px의 정수배로 키운다.
 */
export function HowtoGuide({ aiEnabled, onClose }: Props) {
  const all = steps(aiEnabled)
  const [index, setIndex] = useState(0)
  const [zoom, setZoom] = useState(4)
  const boxRef = useRef<HTMLDivElement>(null)

  // 그림 크기: 너비(8타일 = 128px)와 높이(3타일 = 48px, 글과 버튼 자리를 뺀 나머지)에 맞는 가장 큰 정수배
  useLayoutEffect(() => {
    const box = boxRef.current?.parentElement
    if (!box) return
    const fit = () => {
      const byWidth = Math.floor((box.clientWidth - 48) / 128)
      const byHeight = Math.floor((box.clientHeight - 300) / 48)
      setZoom(Math.max(2, Math.min(6, byWidth, byHeight)))
    }
    fit()
    const ro = new ResizeObserver(fit)
    ro.observe(box)
    return () => ro.disconnect()
  }, [])

  // ←/→로 오가고, Space·Enter는 조사 결과 창처럼 다음으로 넘기다가 마지막에 닫는다
  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (ignoreKey(e)) return
      if (e.key === 'ArrowRight') setIndex((n) => Math.min(all.length - 1, n + 1))
      else if (e.key === 'ArrowLeft') setIndex((n) => Math.max(0, n - 1))
      else if (CONFIRM_KEYS.has(e.code)) {
        e.preventDefault()
        if (e.repeat) return
        if (index >= all.length - 1) onClose()
        else setIndex(index + 1)
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [all.length, index, onClose])

  const step = all[index]
  const last = index === all.length - 1
  return (
    <div className="guide" ref={boxRef}>
      <div className="guide-steps" role="tablist" aria-label="조사 방법 단계">
        {all.map((s, n) => (
          <button key={s.title} role="tab" aria-selected={n === index} className="tab" onClick={() => setIndex(n)}>
            {n + 1}. {s.title}
          </button>
        ))}
      </div>

      <div className="guide-body" role="tabpanel" aria-label={`${index + 1}. ${step.title}`}>
        <HowtoScene key={step.title} scene={step.scene} label={step.label} zoom={zoom}>
          {step.overlay}
        </HowtoScene>
        <div className="guide-card" style={{ width: 128 * zoom }}>
          <h3>
            {index + 1}. {step.title}
          </h3>
          <p>{step.text}</p>
        </div>
      </div>

      <div className="guide-nav" style={{ width: 128 * zoom }}>
        <button className="btn" disabled={index === 0} onClick={() => setIndex(index - 1)}>
          이전 <kbd>←</kbd>
        </button>
        <span className="guide-dots" aria-label={`${all.length}단계 중 ${index + 1}단계`}>
          {all.map((s, n) => (
            <span key={s.title} className={n === index ? 'pip on' : 'pip'} />
          ))}
        </span>
        {last ? (
          <button className="btn primary" onClick={onClose}>
            닫고 조사하기 <kbd>Space</kbd>
          </button>
        ) : (
          <button className="btn primary" onClick={() => setIndex(index + 1)}>
            다음 <kbd>Space</kbd>
          </button>
        )}
      </div>
    </div>
  )
}

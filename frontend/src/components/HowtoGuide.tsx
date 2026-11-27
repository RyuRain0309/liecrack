import { type ReactNode, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { CONFIRM_KEYS, ignoreKey } from '../keys'
import { HOWTO_SCENES, type HowtoScene as Scene } from '../world/look'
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

/** 한 판의 순서대로 다섯 단계: 조사 → 대화 → 감정 → 모순 지적 → 범인 지목 */
function steps(maxCredibility: number, aiEnabled: boolean): Step[] {
  return [
    {
      title: '조사',
      scene: HOWTO_SCENES.investigate,
      label: '탐정이 머리 위에 ?가 뜬 괘종시계 앞에서 Space를 누르는 그림',
      overlay: <kbd className="scene-key">Space</kbd>,
      text: (
        <>
          방향키·WASD로 배를 걸어 다니며(Shift를 누르고 있으면 달린다), 머리 위에 ?가 뜬 곳을 바라보고 Space나 Enter를
          누른다. 클릭하면 그곳까지 걸어가
          살핀다. 먼저 시신부터 살펴보자. 찾은 단서는 Space로 한 장씩 넘겨 보고, 수첩(Tab, 칸은 Q·E)에 남는다. 이동·조사·질문에는
          제한이 없다.
        </>
      ),
    },
    {
      title: '대화',
      scene: HOWTO_SCENES.talk,
      label: '탐정이 모자를 들어 인사하자 이름이 ???인 사람이 자기를 소개하는 그림',
      overlay: <span className="scene-chip">누구신가요?</span>,
      text: (
        <>
          사람에게 말을 걸면 채팅 창이 열린다. 이름이 ???인 사람은 먼저 자기를 소개하고, 그때 이름과 용의자인지
          승무원인지 알게 된다. 입력창 위의 추천 질문을 누르거나
          {aiEnabled ? ' 문장으로 직접 묻는다(AI가 인물을 연기한다).' : ' 수첩의 단서를 첨부해 묻는다.'} 털어놓은 증언은
          수첩에 남는다.
        </>
      ),
    },
    {
      title: '감정',
      scene: HOWTO_SCENES.analyze,
      label: '탐정이 의무실에서 선상 의사에게 감정을 맡기는 그림',
      overlay: <span className="scene-chip">감정 의뢰</span>,
      text: (
        <>
          찾은 단서를 채팅에 첨부해 승무원에게 보내면 감정을 맡긴다. 분야가 맞으면 감정 결과가 새 단서가 된다(시신은
          선상 의사, 통신 기록은 통신 담당). 분야가 아니면 거절할 뿐 벌점은 없다. 막히면 승무원에게 조언을 구한다.
        </>
      ),
    },
    {
      title: '모순 지적',
      scene: HOWTO_SCENES.contradict,
      label: '탐정이 용의자를 가리키며 모순을 지적하는 그림',
      overlay: <span className="scene-chip">모순 지적</span>,
      text: (
        <>
          용의자의 증언과 맞지 않는 증거를 찾으면, 채팅에서 그 증언 말풍선의 "이 증언에 모순 지적"을 누르고 증거를 고른다.
          맞으면 숨기던 것을 털어놓고, 틀리면 신뢰도가 1 깎인다. {maxCredibility}칸을 모두 잃으면 수사에서 빠진다.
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
          준비가 되면 "범인 지목하러 가기"로 범인을 고른다. 범인은 기회·수단·동기를 차례로 반론하고, 반론마다 수첩의
          증거를 내밀어 모두 깨면 자백한다. 증거가 모자라면 신뢰도 1을 내고 물러나 더 조사할 수 있다.
        </>
      ),
    },
  ]
}

interface Props {
  maxCredibility: number
  aiEnabled: boolean
  /** 마지막 단계에서 닫고 조사를 이어 간다 */
  onClose: () => void
}

/**
 * 조사 방법: 한 단계씩 크게 보여 주고 이전·다음(←/→ 키)으로 넘긴다. 위의 단계 칸을 누르면 바로 간다.
 * 그림은 창 크기에 맞춰 맵 1픽셀 = 2~6px의 정수배로 키운다.
 */
export function HowtoGuide({ maxCredibility, aiEnabled, onClose }: Props) {
  const all = steps(maxCredibility, aiEnabled)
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
        <div className="guide-text" style={{ maxWidth: 128 * zoom }}>
          <h3>
            {index + 1}. {step.title}
          </h3>
          <p>{step.text}</p>
        </div>
      </div>

      <div className="guide-nav">
        <button className="btn" disabled={index === 0} onClick={() => setIndex(index - 1)}>
          이전 <kbd>←</kbd>
        </button>
        <span className="muted small">
          {index + 1} / {all.length}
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

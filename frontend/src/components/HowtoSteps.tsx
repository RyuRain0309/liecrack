import { HOWTO_SCENES } from '../world/look'
import { HowtoScene } from './HowtoScene'

/** 조사 방법 네 단계: 맵 타일로 그린 그림 + 두 줄 설명. 맵 화면의 도움말에서 보여 준다. */
export function HowtoSteps({ aiEnabled }: { aiEnabled: boolean }) {
  return (
    <>
      <ol className="steps">
        <li>
          <HowtoScene scene={HOWTO_SCENES.investigate} label="탐정이 머리 위에 ?가 뜬 괘종시계 앞에서 Space를 누르는 그림">
            <kbd className="scene-key">Space</kbd>
          </HowtoScene>
          <h3>조사</h3>
          <p>?가 뜬 곳을 살피고 사람에게 말을 건다. 시신부터 보자. 알아낸 것은 수첩에 남는다.</p>
        </li>
        <li>
          <HowtoScene scene={HOWTO_SCENES.analyze} label="탐정이 의무실에서 선의에게 감정을 맡기는 그림">
            <span className="scene-chip">감정 의뢰</span>
          </HowtoScene>
          <h3>감정</h3>
          <p>단서를 채팅에 첨부해 맞는 승무원에게 보내면 감정해 준다. 막히면 조언을 구한다.</p>
        </li>
        <li>
          <HowtoScene scene={HOWTO_SCENES.contradict} label="탐정이 용의자를 가리키며 모순을 지적하는 그림">
            <span className="scene-chip">모순 지적</span>
          </HowtoScene>
          <h3>모순 지적</h3>
          <p>증언 말풍선에서 모순 지적을 누르고 맞지 않는 증거를 고른다. 틀리면 신뢰도 -1.</p>
        </li>
        <li>
          <HowtoScene scene={HOWTO_SCENES.accuse} label="탐정이 범인을 가리키자 범인이 움찔하는 그림">
            <span className="scene-mark">반론을 깼다</span>
          </HowtoScene>
          <h3>범인 지목</h3>
          <p>반론마다 증거를 내밀어 깨면 자백한다. 막히면 신뢰도 1을 내고 물러난다.</p>
        </li>
      </ol>
      <p className="muted small help-keys">
        <kbd>방향키</kbd>·<kbd>WASD</kbd> 걷기, <kbd>Space</kbd>·<kbd>Enter</kbd> 바라보는 사람·물건 조사, 클릭하면 그곳까지
        걷기, <kbd>Tab</kbd> 수첩, <kbd>Esc</kbd> 창 닫기. 처음 보는 사람은 말을 걸면 자기를 소개한다.
        {aiEnabled && ' 추천 질문 말고 문장으로 직접 물어도 된다(AI가 인물을 연기한다).'}
      </p>
    </>
  )
}

package kr.honestinvestigator.scenario.model;

/**
 * 기본 질문에 단서 없이 하는 대답. 수첩에 남지 않는다.
 * 그 인물에게 그 주제의 단서(TALK 출처)가 없을 때 회피 대사 대신 쓴다.
 * 예: 승객 이야기를 물었을 때 보안팀장 "승객들 이야기는 제 소관이 아닙니다. 객실 매니저가 잘 압니다."
 *
 * @param text 인물의 말(따옴표 없이). 사건 사실을 새로 털어놓지 않는다
 */
public record Reply(String npcId, Topic topic, String text) {
}

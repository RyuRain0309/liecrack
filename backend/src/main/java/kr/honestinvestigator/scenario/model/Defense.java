package kr.honestinvestigator.scenario.model;

/**
 * 범인이 아닌 용의자가 범인으로 지목당했을 때 하는 반론. 어떤 증거로도 깨지지 않는다.
 * 지목이 맞았는지 첫마디로 티가 나지 않게, 범인의 첫 반론과 같은 갈래(보통 기회)로 쓴다.
 *
 * @param npcId 용의자
 * @param claim 반론 대사
 */
public record Defense(String npcId, String claim) {
}

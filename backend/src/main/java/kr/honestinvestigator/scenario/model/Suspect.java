package kr.honestinvestigator.scenario.model;

/**
 * 용의자. 사건 내내 {@code roomId}에 머문다.
 *
 * @param persona 말투와 성격(AI 연기용). 범인 여부나 숨기는 사실은 넣지 않는다
 * @param deflect 할 말이 없을 때의 대사
 * @param retort  엉뚱한 증거로 몰아붙였을 때 받아치는 대사
 */
public record Suspect(
        String npcId,
        String name,
        String description,
        String roomId,
        String persona,
        String deflect,
        String retort) {
}

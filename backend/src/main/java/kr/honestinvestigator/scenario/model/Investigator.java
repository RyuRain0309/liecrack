package kr.honestinvestigator.scenario.model;

/**
 * 배에 상주하는 동료 수사관. 믿을 수 있는 정보원이며, 맞는 증거를 건네면 감정해 준다.
 *
 * @param role      직책. 예: 선상 의사
 * @param persona   말투와 성격(AI 연기용). 사건 정보는 넣지 않는다
 * @param specialty 감정할 수 있는 분야(플레이어에게 보여 준다)
 * @param deflect   할 말이 없을 때의 대사
 */
public record Investigator(
        String npcId,
        String name,
        String role,
        String description,
        String roomId,
        String persona,
        String specialty,
        String deflect) {
}

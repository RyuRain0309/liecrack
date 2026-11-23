package kr.honestinvestigator.scenario.model;

/** 단서가 나오는 곳. type이 POINT면 pointId, NPC면 npcId를 쓴다. */
public record ClueSource(SourceType type, String pointId, String npcId) {

    public static ClueSource point(String pointId) {
        return new ClueSource(SourceType.POINT, pointId, null);
    }

    public static ClueSource npc(String npcId) {
        return new ClueSource(SourceType.NPC, null, npcId);
    }
}

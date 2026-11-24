package kr.honestinvestigator.scenario.model;

/**
 * 단서를 얻는 방법. type에 따라 쓰는 필드가 다르다(스키마가 강제).
 * <ul>
 *   <li>POINT: {@code pointId}</li>
 *   <li>TALK: {@code npcId} + ({@code topic} 또는 {@code about} = 수첩에 있어야 하는 단서 id)</li>
 *   <li>ANALYSIS: {@code npcId}(수사관) + {@code input}(건넬 단서 id)</li>
 *   <li>BREAK: {@code contradictionId}</li>
 * </ul>
 */
public record ClueSource(
        SourceType type,
        String pointId,
        String npcId,
        Topic topic,
        String about,
        String input,
        String contradictionId) {

    public static ClueSource point(String pointId) {
        return new ClueSource(SourceType.POINT, pointId, null, null, null, null, null);
    }

    public static ClueSource talk(String npcId, Topic topic) {
        return new ClueSource(SourceType.TALK, null, npcId, topic, null, null, null);
    }

    public static ClueSource talkAbout(String npcId, String about) {
        return new ClueSource(SourceType.TALK, null, npcId, null, about, null, null);
    }

    public static ClueSource analysis(String npcId, String input) {
        return new ClueSource(SourceType.ANALYSIS, null, npcId, null, null, input, null);
    }

    public static ClueSource breakOf(String contradictionId) {
        return new ClueSource(SourceType.BREAK, null, null, null, null, null, contradictionId);
    }
}

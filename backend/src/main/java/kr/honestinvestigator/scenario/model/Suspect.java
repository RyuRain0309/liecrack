package kr.honestinvestigator.scenario.model;

import java.util.List;
import java.util.Map;

/**
 * 용의자 NPC. 사건 내내 {@code roomId}에 머문다(라운드별 이동은 아직 없음).
 * {@code lies}/{@code secrets}는 이후 AI NPC 대화의 근거 데이터.
 *
 * @param answers 직업별 답변(jobId → 대사). 그 직업의 질문에 새로 줄 단서가 없을 때 하는 말.
 */
public record Suspect(
        String npcId,
        String name,
        String description,
        String roomId,
        String alibi,
        List<String> lies,
        List<String> secrets,
        Map<String, String> answers) {

    public Suspect {
        lies = Lists.orEmpty(lies);
        secrets = Lists.orEmpty(secrets);
        answers = answers == null ? Map.of() : Map.copyOf(answers);
    }
}

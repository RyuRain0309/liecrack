package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 용의자 NPC. 사건 내내 {@code roomId}에 머문다(라운드별 이동은 아직 없음).
 * {@code lies}/{@code secrets}는 이후 AI NPC 대화의 근거 데이터.
 */
public record Suspect(
        String npcId,
        String name,
        String description,
        String roomId,
        String alibi,
        List<String> lies,
        List<String> secrets) {

    public Suspect {
        lies = Lists.orEmpty(lies);
        secrets = Lists.orEmpty(secrets);
    }
}

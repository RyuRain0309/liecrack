package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 용의자 증언(statementId)과 그것을 깨는 증거. evidence 중 하나라도 내밀면 깨진다.
 * 깨지면 {@code reaction}을 말하고, source가 BREAK인 단서들을 털어놓는다.
 */
public record Contradiction(String contradictionId, String statementId, List<String> evidence, String reaction) {

    public Contradiction {
        evidence = Lists.orEmpty(evidence);
    }
}

package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 용의자 증언(statementId)과 그것을 깨는 증거. evidence 중 하나라도 내밀면 깨진다.
 * 깨지면 {@code reaction}을 말하고, source가 BREAK인 단서들을 털어놓는다.
 *
 * @param clears 깨지면 그 용의자의 혐의가 풀린다(함정 용의자의 거짓말). 범인의 모순에는 쓸 수 없다
 */
public record Contradiction(String contradictionId, String statementId, List<String> evidence, String reaction,
                            Boolean clears) {

    public Contradiction {
        evidence = Lists.orEmpty(evidence);
        clears = Boolean.TRUE.equals(clears);
    }

    public Contradiction(String contradictionId, String statementId, List<String> evidence, String reaction) {
        this(contradictionId, statementId, evidence, reaction, false);
    }
}

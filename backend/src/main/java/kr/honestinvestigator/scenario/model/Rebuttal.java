package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 최후의 반론 하나. 범인으로 지목당한 용의자가 차례로 내세우는 반론과, 그것을 깨는 증거.
 *
 * @param label    무엇에 대한 반론인지. 예: 기회, 수단, 동기
 * @param claim    범인의 반론 대사
 * @param evidence 이 중 하나라도 내밀면 반론이 깨진다
 * @param reply    깨졌을 때 범인의 대사
 */
public record Rebuttal(String label, String claim, List<String> evidence, String reply) {

    public Rebuttal {
        evidence = Lists.orEmpty(evidence);
    }
}

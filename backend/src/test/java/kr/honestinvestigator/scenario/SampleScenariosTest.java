package kr.honestinvestigator.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.validation.ClueReachability;
import org.junit.jupiter.api.Test;

/** 1단계 완료 기준: 실제 샘플 맵/사건이 검증을 모두 통과한다. */
class SampleScenariosTest {

    private final ScenarioCatalog catalog = ScenarioRegistry.load("classpath*:scenarios");

    @Test
    void 샘플_시나리오는_오류도_경고도_없다() {
        assertThat(catalog.formatReport()).isEmpty();
        assertThat(catalog.hasErrors()).isFalse();
        assertThat(catalog.maps()).containsOnlyKeys("cruise_01");
        assertThat(catalog.cases()).containsOnlyKeys("case_001", "case_002");
    }

    @Test
    void case_001_직업_연계_라운드() {
        ClueReachability r = ClueReachability.compute(catalog.cases().get("case_001").clues());
        assertThat(r.earliestRound("c1_cause_of_death")).hasValue(1);
        assertThat(r.earliestRound("c1_infirmary_visit")).hasValue(1); // 선의가 혼자 이어서 찾음
        assertThat(r.earliestRound("c1_infirmary_visit", "purser")).hasValue(2); // 객실 매니저는 공유받아야 함
        assertThat(r.earliestRound("c1_spare_card")).hasValue(2);      // 사인(선의/형사) 공유 → 보안/객실
        assertThat(r.earliestRound("c1_jeong_confront")).hasValue(3);  // 예비 카드(보안/객실) 공유 → 형사
    }

    @Test
    void case_002_직업_연계_라운드() {
        CaseFile c = catalog.cases().get("case_002");
        ClueReachability r = ClueReachability.compute(c.clues());
        assertThat(r.earliestRound("c2_lure_call")).hasValue(2);
        assertThat(r.earliestRound("c2_shift_roster")).hasValue(2);
        assertThat(r.earliestRound("c2_grease_glove")).hasValue(3);
        assertThat(r.earliestRound("c2_debt_messages")).hasValue(2); // 통신사가 기관실 통화를 찾고 이어서 확인
        assertThat(r.earliestRound("c2_infirmary_hand")).hasValue(4);
        assertThat(c.meta().rounds()).isEqualTo(4);
    }
}

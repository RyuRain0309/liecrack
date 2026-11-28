package kr.honestinvestigator.game.view;

import kr.honestinvestigator.game.SamplePlaythroughTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 샘플 사건을 끝까지 푸는 동안 매 행동 뒤의 화면 데이터에 유출이 없다. */
class PlaythroughLeakTest {

    @ParameterizedTest
    @ValueSource(strings = {"case_001", "case_002"})
    void 매_행동_뒤_화면에_유출이_없다(String caseId) {
        SamplePlaythroughTest.solve(caseId, LeakCheck::assertNoLeak);
    }

    @ParameterizedTest
    @ValueSource(strings = {"case_001", "case_002"})
    void 엉뚱한_사람을_지목했다가_물러나도_화면에_유출이_없다(String caseId) {
        SamplePlaythroughTest.solveAfterWrongAccusation(caseId, LeakCheck::assertNoLeak);
    }
}

package kr.honestinvestigator.scenario.validation;

import static kr.honestinvestigator.scenario.Fixtures.clue;
import static kr.honestinvestigator.scenario.Fixtures.codes;
import static kr.honestinvestigator.scenario.Fixtures.strings;
import static kr.honestinvestigator.scenario.Fixtures.tinyCaseTree;
import static kr.honestinvestigator.scenario.Fixtures.tinyMap;
import static kr.honestinvestigator.scenario.Fixtures.toCase;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 최소 유효 사건(fixtures/tiny)을 규칙별로 하나씩 망가뜨려 기대한 코드가 나오는지 확인한다.
 * <pre>
 * 맵: job_a~d, p_start[a,b] - p_mid[b,c] - p_end[c,d,a]
 * k1 @p_start [a,b]
 * k2 @p_mid   [b,c] requires k1 -> 범인   (b가 k1을 직접 봄: 1라운드)
 * k3 @p_end   [c,d] requires k1 -> 범인   (c,d는 k1을 못 봄: 공유받아 2라운드)
 * k4 NPC n_other [a,d] 레드헤링
 * solutionPath: k1, k2, k3 / rounds 3
 * </pre>
 */
class CaseValidatorTest {

    private final CaseValidator validator = new CaseValidator();

    private List<ValidationIssue> validate(ObjectNode caseTree) {
        return validator.validate(toCase(caseTree), tinyMap());
    }

    @Test
    void 유효한_사건은_이슈가_없다() {
        assertThat(validate(tinyCaseTree())).isEmpty();
    }

    @Test
    void 맵이_없으면_오류() {
        assertThat(codes(validator.validate(toCase(tinyCaseTree()), null)))
                .containsExactly(IssueCode.CASE_UNKNOWN_MAP);
    }

    // --- 참조 무결성 ---

    @Test
    void 단서_id_중복() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k4").put("clueId", "k1");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_DUPLICATE_ID);
    }

    @Test
    void 맵에_없는_조사_포인트() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) clue(tree, "k2").get("source")).put("pointId", "p_nowhere");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_POINT);
    }

    @Test
    void 용의자_목록에_없는_NPC_출처() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) clue(tree, "k4").get("source")).put("npcId", "n_ghost");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_NPC);
    }

    @Test
    void 맵에_없는_직업에게_공개() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k4").set("revealedTo", strings("job_a", "job_d", "job_ghost"));
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_JOB);
    }

    @Test
    void 조사_포인트를_조사할_수_없는_직업에게_공개() {
        ObjectNode tree = tinyCaseTree();
        // p_start 는 job_a, job_b 만 조사 가능
        clue(tree, "k1").set("revealedTo", strings("job_a", "job_b", "job_c"));
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_JOB_CANNOT_INVESTIGATE_POINT);
    }

    @Test
    void 가리키는_NPC가_없음() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k4").put("pointsTo", "n_ghost");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_NPC);
    }

    @Test
    void 없는_선행_단서() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) clue(tree, "k2").get("unlock")).set("requires", strings("k_ghost"));
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_CLUE);
    }

    @Test
    void 선행_단서_순환() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k1").putObject("unlock").set("requires", strings("k2"));
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).contains(IssueCode.CASE_UNLOCK_CYCLE, IssueCode.CASE_CLUE_UNREACHABLE);
        // 순환 당사자(k1, k2)는 CYCLE, 그 뒤에 매달린 k3 는 UNREACHABLE
        assertThat(issues).filteredOn(i -> i.code() == IssueCode.CASE_UNLOCK_CYCLE).hasSize(2);
        assertThat(issues).filteredOn(i -> i.code() == IssueCode.CASE_CLUE_UNREACHABLE)
                .extracting(ValidationIssue::path).containsExactly("clues[k3]");
    }

    @Test
    void fromRound가_라운드_수보다_크면_오류() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k4").putObject("unlock").put("fromRound", 4);
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_FROM_ROUND_OUT_OF_RANGE);
    }

    @Test
    void 범인이_용의자_목록에_없음() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("truth")).put("culpritNpcId", "n_ghost");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_UNKNOWN_NPC);
    }

    @Test
    void 정답_동기가_선택지에_없음() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("truth")).put("motiveId", "m_ghost");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_OPTION);
    }

    @Test
    void 선택지가_2개_미만() {
        ObjectNode tree = tinyCaseTree();
        ((ArrayNode) tree.get("methodOptions")).remove(1);
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_TOO_FEW_OPTIONS);
    }

    @Test
    void 피해자_위치가_맵에_없음() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("victim")).put("foundAtPointId", "p_nowhere");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_POINT);
    }

    @Test
    void 용의자_위치가_맵에_없음() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("suspects").get(1)).put("roomId", "r_nowhere");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_ROOM);
    }

    @Test
    void 타임라인_참조가_없음() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("truth").get("timeline").get(0)).put("npcId", "n_ghost").put("roomId", "r_nowhere");
        assertThat(codes(validate(tree))).containsExactlyInAnyOrder(IssueCode.CASE_UNKNOWN_NPC, IssueCode.CASE_UNKNOWN_ROOM);
    }

    // --- 풀이 가능성 ---

    @Test
    void 풀이_경로_중복() {
        ObjectNode tree = tinyCaseTree();
        ((ArrayNode) tree.get("solutionPath")).add("k1");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_SOLUTION_DUPLICATE);
    }

    @Test
    void 풀이_경로에_없는_단서() {
        ObjectNode tree = tinyCaseTree();
        ((ArrayNode) tree.get("solutionPath")).add("k_ghost");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_CLUE);
    }

    @Test
    void 풀이_경로에_레드헤링() {
        ObjectNode tree = tinyCaseTree();
        ((ArrayNode) tree.get("solutionPath")).add("k4");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_SOLUTION_RED_HERRING);
    }

    @Test
    void 핵심_단서는_2개_직업_이상에게_공개() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k2").set("revealedTo", strings("job_b"));
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_SOLUTION_TOO_FEW_JOBS);
    }

    @Test
    void 범인을_가리키는_핵심_단서가_없음() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k2").putNull("pointsTo");
        clue(tree, "k3").putNull("pointsTo");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_SOLUTION_NOT_POINTING_CULPRIT);
    }

    @Test
    void 핵심_단서가_다른_사람을_가리킴() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k3").put("pointsTo", "n_other");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_SOLUTION_POINTS_ELSEWHERE);
    }

    @Test
    void 핵심_단서를_라운드_안에_얻을_수_없음() {
        ObjectNode tree = tinyCaseTree();
        // k3 는 다른 직업이 찾은 k1 을 공유받아야 하므로 최소 2라운드
        ((ObjectNode) tree.get("meta")).put("rounds", 1);
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).containsExactly(IssueCode.CASE_SOLUTION_TOO_LATE);
        assertThat(issues.getFirst().path()).isEqualTo("solutionPath[k3]");
    }

    @Test
    void 받을_단서가_없는_직업() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k3").set("revealedTo", strings("job_c", "job_a"));
        clue(tree, "k4").set("revealedTo", strings("job_a"));
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).containsExactly(IssueCode.CASE_JOB_WITHOUT_CLUE);
        assertThat(issues.getFirst().message()).contains("job_d");
    }

    @Test
    void 핵심_단서가_없는_직업은_경고() {
        ObjectNode tree = tinyCaseTree();
        // job_d 는 레드헤링 k4 만 볼 수 있게 됨
        clue(tree, "k3").set("revealedTo", strings("job_c", "job_a"));
        List<ValidationIssue> issues = validate(tree);
        // job_d 는 거짓 버전이 있는 단서도 못 보게 되어 CASE_JOB_CANNOT_LIE 경고도 함께 나온다
        assertThat(codes(issues)).containsExactlyInAnyOrder(IssueCode.CASE_JOB_WITHOUT_SOLUTION_CLUE,
                IssueCode.CASE_JOB_CANNOT_LIE);
        assertThat(issues).noneMatch(ValidationIssue::isError);
    }

    @Test
    void 답변의_직업이_맵에_없으면_오류() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("suspects").get(0).get("answers")).put("job_ghost", "누구세요");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_JOB);
    }

    @Test
    void 직업별_답변이_빠지면_경고() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("suspects").get(1).get("answers")).remove("job_c");
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).containsExactly(IssueCode.CASE_NPC_NO_ANSWER);
        assertThat(issues.getFirst().path()).isEqualTo("suspects[n_other].answers");
        assertThat(issues.getFirst().isError()).isFalse();
    }

    @Test
    void 거짓_버전이_있는_단서가_없는_직업은_경고() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k3").remove("falseText"); // job_c, job_d 는 거짓말할 단서가 없어진다
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).containsExactly(IssueCode.CASE_JOB_CANNOT_LIE);
        assertThat(issues).extracting(ValidationIssue::message).anyMatch(m -> m.contains("job_c"))
                .anyMatch(m -> m.contains("job_d"));
    }
}

package kr.honestinvestigator.scenario.validation;

import static kr.honestinvestigator.scenario.Fixtures.clue;
import static kr.honestinvestigator.scenario.Fixtures.codes;
import static kr.honestinvestigator.scenario.Fixtures.contradiction;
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
 * 맵: r_start(p_start, 수사관 i_doc) - r_mid(p_mid) - r_end(p_end)
 * k_body    @p_start
 * k_cause   i_doc 감정(k_body)
 * k_trace   @p_mid requires k_cause
 * k_motive  @p_end
 * k_alibi   범인 ALIBI 증언      k_other  다른 사람 ALIBI 증언
 * k_doc_note i_doc about k_trace
 * x_alibi: k_alibi ← k_trace | k_doc_note → k_confess(BREAK)
 * 입증: 기회 k_confess|k_trace, 수단 k_cause, 동기 k_motive
 * </pre>
 */
class CaseValidatorTest {

    private final CaseValidator validator = new CaseValidator();

    private List<ValidationIssue> validate(ObjectNode caseTree) {
        return validator.validate(toCase(caseTree), tinyMap());
    }

    private static ObjectNode source(ObjectNode tree, String clueId) {
        return (ObjectNode) clue(tree, clueId).get("source");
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
        clue(tree, "k_other").put("clueId", "k_body");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_DUPLICATE_ID);
    }

    @Test
    void 용의자_id가_수사관_id와_겹치면_오류() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("suspects").get(1)).put("npcId", "i_doc");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_DUPLICATE_ID);
    }

    @Test
    void 맵에_없는_조사_지점() {
        ObjectNode tree = tinyCaseTree();
        source(tree, "k_motive").put("pointId", "p_nowhere");
        // 동기 칸에 낼 단서가 사라지므로 입증 불가도 함께 나온다
        assertThat(codes(validate(tree)))
                .containsExactlyInAnyOrder(IssueCode.CASE_UNKNOWN_POINT, IssueCode.CASE_REBUTTAL_UNREACHABLE);
    }

    @Test
    void 없는_인물에게_묻는_단서() {
        ObjectNode tree = tinyCaseTree();
        source(tree, "k_other").put("npcId", "n_ghost");
        // 다른 사람에게서 얻을 증언이 없어지고 알리바이를 물을 대답도 없어져 경고도 나온다
        assertThat(codes(validate(tree))).containsExactlyInAnyOrder(IssueCode.CASE_UNKNOWN_NPC,
                IssueCode.CASE_NPC_SILENT, IssueCode.CASE_TOPIC_UNANSWERED);
    }

    @Test
    void 수사관에게도_물을_수_있다() {
        ObjectNode tree = tinyCaseTree();
        source(tree, "k_other").put("npcId", "i_doc").put("topic", "DUTY");
        ((ArrayNode) tree.get("replies")).remove(4); // i_doc DUTY는 이제 단서로 대답한다
        // n_other에게서 얻을 것이 없고, 알리바이를 물을 대답도 없어졌다는 경고만 남는다
        assertThat(codes(validate(tree)))
                .containsExactlyInAnyOrder(IssueCode.CASE_NPC_SILENT, IssueCode.CASE_TOPIC_UNANSWERED);
    }

    // --- 기본 질문 대답(replies) ---

    @Test
    void 기본_질문에_대답이_없으면_경고() {
        ObjectNode tree = tinyCaseTree();
        ((ArrayNode) tree.get("replies")).remove(4); // i_doc DUTY
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_TOPIC_UNANSWERED);
    }

    @Test
    void 단서_대답이_있는_주제의_대답은_쓰이지_않아_경고() {
        ObjectNode tree = tinyCaseTree();
        ((ArrayNode) tree.get("replies")).addObject().put("npcId", "n_culprit").put("topic", "ALIBI").put("text", "-");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_REPLY_UNUSED);
    }

    @Test
    void 같은_주제의_대답이_둘이면_경고() {
        ObjectNode tree = tinyCaseTree();
        ((ArrayNode) tree.get("replies")).addObject().put("npcId", "i_doc").put("topic", "DUTY").put("text", "-");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_REPLY_UNUSED);
    }

    @Test
    void 대답의_인물과_주제도_확인한다() {
        ObjectNode tree = tinyCaseTree();
        ArrayNode replies = (ArrayNode) tree.get("replies");
        replies.addObject().put("npcId", "n_ghost").put("topic", "VICTIM").put("text", "-");
        replies.addObject().put("npcId", "n_culprit").put("topic", "DUTY").put("text", "-");
        assertThat(codes(validate(tree)))
                .containsExactlyInAnyOrder(IssueCode.CASE_UNKNOWN_NPC, IssueCode.CASE_TOPIC_NOT_FOR_NPC);
    }

    @Test
    void 용의자에게_승무원용_주제를_쓰면_오류() {
        ObjectNode tree = tinyCaseTree();
        source(tree, "k_other").put("topic", "DUTY");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_TOPIC_NOT_FOR_NPC);
    }

    @Test
    void 승무원에게_알리바이를_물으면_오류() {
        ObjectNode tree = tinyCaseTree();
        source(tree, "k_other").put("npcId", "i_doc");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_TOPIC_NOT_FOR_NPC);
    }

    @Test
    void about이_없는_단서를_가리키면_오류() {
        ObjectNode tree = tinyCaseTree();
        source(tree, "k_doc_note").put("about", "k_ghost");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_CLUE);
    }

    @Test
    void 용의자에게_감정을_맡기면_오류() {
        ObjectNode tree = tinyCaseTree();
        source(tree, "k_cause").put("npcId", "n_other");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_ANALYST_NOT_INVESTIGATOR);
    }

    @Test
    void 감정_대상이_없는_단서면_오류() {
        ObjectNode tree = tinyCaseTree();
        source(tree, "k_cause").put("input", "k_ghost");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_UNKNOWN_CLUE);
    }

    @Test
    void 없는_선행_단서() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k_motive").set("requires", strings("k_ghost"));
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_UNKNOWN_CLUE);
    }

    @Test
    void BREAK_출처가_없는_모순을_가리키면_오류() {
        ObjectNode tree = tinyCaseTree();
        source(tree, "k_confess").put("contradictionId", "x_ghost");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_UNKNOWN_CONTRADICTION);
    }

    @Test
    void BREAK_단서에는_requires를_둘_수_없다() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k_confess").set("requires", strings("k_motive"));
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_BREAK_CLUE_REQUIRES);
    }

    @Test
    void 범인이_용의자가_아니면_오류() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("truth")).put("culpritNpcId", "i_doc");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_UNKNOWN_NPC);
    }

    @Test
    void 타임라인의_없는_방() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("truth").get("timeline").get(0)).put("roomId", "r_nowhere");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_UNKNOWN_ROOM);
    }

    // --- 모순 ---

    @Test
    void 모순_대상이_물증이면_오류() {
        ObjectNode tree = tinyCaseTree();
        contradiction(tree, "x_alibi").put("statementId", "k_motive");
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_CONTRADICTION_NOT_SUSPECT_TESTIMONY);
    }

    @Test
    void 모순_대상이_수사관의_증언이면_오류() {
        ObjectNode tree = tinyCaseTree();
        contradiction(tree, "x_alibi").put("statementId", "k_doc_note");
        contradiction(tree, "x_alibi").set("evidence", strings("k_trace"));
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_CONTRADICTION_NOT_SUSPECT_TESTIMONY);
    }

    @Test
    void 자백도_다시_깰_수_있는_용의자_증언이다() {
        ObjectNode tree = tinyCaseTree();
        ObjectNode second = ((ArrayNode) tree.get("contradictions")).addObject();
        second.put("contradictionId", "x_confess").put("statementId", "k_confess").put("reaction", "두 번째 반응");
        second.set("evidence", strings("k_motive"));
        assertThat(validate(tree)).isEmpty();
    }

    @Test
    void 범인의_혐의를_풀_수는_없다() {
        ObjectNode tree = tinyCaseTree();
        contradiction(tree, "x_alibi").put("clears", true);
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_CULPRIT_CLEARED);
    }

    @Test
    void 조사_지점이_아닌_단서에_before_found를_쓰면_경고() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k_motive").put("before", "아무것도 아닌 것 같다");
        clue(tree, "k_alibi").put("found", "그러고 보니");
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).containsExactly(IssueCode.CASE_POINT_TEXT_UNUSED);
        assertThat(issues).extracting(ValidationIssue::path)
                .containsExactlyInAnyOrder("clues[k_motive].before", "clues[k_alibi]");
    }

    @Test
    void 증언_자신을_증거로_쓰면_오류() {
        ObjectNode tree = tinyCaseTree();
        contradiction(tree, "x_alibi").set("evidence", strings("k_trace", "k_alibi"));
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_CONTRADICTION_SELF_EVIDENCE);
    }

    @Test
    void 같은_증언에_모순이_둘이면_오류() {
        ObjectNode tree = tinyCaseTree();
        ObjectNode copy = ((ArrayNode) tree.get("contradictions")).addObject();
        copy.put("contradictionId", "x_alibi2").put("statementId", "k_alibi").put("reaction", "-");
        copy.set("evidence", strings("k_motive"));
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_CONTRADICTION_DUPLICATE_TARGET);
    }

    @Test
    void 모순의_증거가_없는_단서면_오류() {
        ObjectNode tree = tinyCaseTree();
        contradiction(tree, "x_alibi").set("evidence", strings("k_ghost"));
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_UNKNOWN_CLUE);
    }

    // --- 풀이 가능성 ---

    @Test
    void 선행_단서가_순환하면_오류() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k_body").set("requires", strings("k_trace"));
        assertThat(codes(validate(tree))).contains(IssueCode.CASE_UNLOCK_CYCLE);
    }

    @Test
    void 선행_단서를_못_얻으면_뒤따르는_단서도_얻을_수_없다() {
        ObjectNode tree = tinyCaseTree();
        // 시신이 없는 지점에 있으면(참조 오류), 시신을 감정해야 나오는 사인은 도달 불가로 따로 보고된다
        source(tree, "k_body").put("pointId", "p_nowhere");
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).contains(IssueCode.CASE_UNKNOWN_POINT, IssueCode.CASE_CLUE_UNREACHABLE);
        assertThat(issues).noneMatch(i -> i.code() == IssueCode.CASE_CLUE_UNREACHABLE
                && i.path().equals("clues[k_body]"));
        assertThat(issues).anyMatch(i -> i.code() == IssueCode.CASE_CLUE_UNREACHABLE
                && i.path().equals("clues[k_cause]"));
    }

    @Test
    void 증거를_얻을_수_없으면_모순을_깰_수_없다() {
        ObjectNode tree = tinyCaseTree();
        // 증거 k_trace는 사인을 알아야 나오는데, 사인 감정의 대상이 자백이라 닭과 달걀이 된다
        source(tree, "k_cause").put("input", "k_confess");
        List<IssueCode> found = List.copyOf(codes(validate(tree)));
        assertThat(found).contains(IssueCode.CASE_CONTRADICTION_UNREACHABLE, IssueCode.CASE_CLUE_UNREACHABLE);
    }

    @Test
    void 반론을_깰_단서를_얻을_수_없으면_오류() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("truth").get("rebuttals").get(2)).set("evidence", strings("k_ghost"));
        assertThat(codes(validate(tree)))
                .containsExactlyInAnyOrder(IssueCode.CASE_UNKNOWN_CLUE, IssueCode.CASE_REBUTTAL_UNREACHABLE);
    }

    // --- 범인이 아닌 용의자를 지목했을 때의 반론 ---

    @Test
    void 범인이_아닌_용의자에게_지목당했을_때의_반론이_없으면_오류() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("truth")).putArray("defenses");
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).containsExactly(IssueCode.CASE_DEFENSE_MISMATCH);
        assertThat(issues.getFirst().message()).contains("n_other");
    }

    @Test
    void 범인의_반론을_defenses에_쓰거나_한_사람에게_둘을_쓰면_오류() {
        ObjectNode tree = tinyCaseTree();
        ArrayNode defenses = (ArrayNode) tree.get("truth").get("defenses");
        defenses.addObject().put("npcId", "n_culprit").put("claim", "범인의 한마디");
        defenses.addObject().put("npcId", "n_other").put("claim", "또 한마디");
        assertThat(validate(tree)).extracting(ValidationIssue::path)
                .containsExactly("truth.defenses[1].npcId", "truth.defenses[2].npcId");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.CASE_DEFENSE_MISMATCH);
    }

    @Test
    void 용의자가_아닌_사람의_반론이면_오류() {
        ObjectNode tree = tinyCaseTree();
        ((ObjectNode) tree.get("truth").get("defenses").get(0)).put("npcId", "i_doc");
        // 수사관은 지목할 수 없고, 다른 사람의 반론은 빠진 셈이다
        assertThat(codes(validate(tree)))
                .containsExactlyInAnyOrder(IssueCode.CASE_UNKNOWN_NPC, IssueCode.CASE_DEFENSE_MISMATCH);
    }

    @Test
    void 범인에게_깰_모순이_없으면_경고() {
        ObjectNode tree = tinyCaseTree();
        // 모순 대상을 다른 사람의 증언으로 옮긴다
        contradiction(tree, "x_alibi").put("statementId", "k_other");
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).containsExactly(IssueCode.CASE_CULPRIT_UNBREAKABLE);
        assertThat(issues.getFirst().isError()).isFalse();
    }

    @Test
    void 이야기할_것이_없는_수사관은_경고() {
        ObjectNode tree = tinyCaseTree();
        source(tree, "k_doc_note").put("npcId", "n_other");
        source(tree, "k_cause").removeAll();
        source(tree, "k_cause").put("type", "POINT").put("pointId", "p_start");
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).containsExactly(IssueCode.CASE_NPC_SILENT);
        assertThat(issues.getFirst().path()).isEqualTo("investigators[i_doc]");
    }
}

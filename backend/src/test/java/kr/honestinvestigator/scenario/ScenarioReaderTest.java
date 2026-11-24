package kr.honestinvestigator.scenario;

import static kr.honestinvestigator.scenario.Fixtures.clue;
import static kr.honestinvestigator.scenario.Fixtures.codes;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.model.CaseIndex;
import kr.honestinvestigator.scenario.model.SourceType;
import kr.honestinvestigator.scenario.model.Topic;
import kr.honestinvestigator.scenario.validation.IssueCode;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

/** JSON 문법 → JSON Schema → 레코드 변환 단계 테스트. 샘플 시나리오의 스키마 준수도 여기서 확인한다. */
class ScenarioReaderTest {

    private final ScenarioReader reader = new ScenarioReader();

    private static InputStream resource(String path) {
        return ScenarioReaderTest.class.getClassLoader().getResourceAsStream(path);
    }

    private static InputStream json(Object tree) {
        return new ByteArrayInputStream(tree.toString().getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void 샘플_맵은_스키마를_통과하고_레코드로_변환된다() {
        Parsed<GameMap> parsed = reader.readMap("cruise_01.json", resource("scenarios/maps/cruise_01.json"));

        assertThat(parsed.issues()).isEmpty();
        GameMap map = parsed.value();
        assertThat(map.mapId()).isEqualTo("cruise_01");
        assertThat(map.detective().name()).isNotBlank();
        assertThat(map.investigators()).hasSize(4);
        assertThat(map.rooms()).hasSize(8);
        assertThat(map.rooms().stream().mapToInt(r -> r.investigationPoints().size()).sum()).isEqualTo(21);
        assertThat(map.cols()).isEqualTo(12);
        assertThat(map.rows()).isEqualTo(9);
    }

    @Test
    void 샘플_사건은_스키마를_통과하고_레코드로_변환된다() {
        for (String id : new String[] {"case_001", "case_002"}) {
            Parsed<CaseFile> parsed = reader.readCase(id + ".json", resource("scenarios/cases/" + id + ".json"));
            assertThat(parsed.issues()).as(id).isEmpty();
            CaseFile c = parsed.value();
            assertThat(c.caseId()).isEqualTo(id);
            for (SourceType type : SourceType.values()) {
                assertThat(c.clues()).as(id + " " + type).anyMatch(clue -> clue.source().type() == type);
            }
            assertThat(c.clues()).anyMatch(clue -> clue.source().about() != null);
            assertThat(c.clues()).anyMatch(clue -> !clue.requires().isEmpty());
            assertThat(c.contradictions()).isNotEmpty();
            assertThat(c.truth().rebuttals()).isNotEmpty();
            assertThat(c.truth().confession()).isNotBlank();
        }
    }

    @Test
    void 출처_종류별_필드를_읽는다() {
        CaseFile c = reader.readCase("tiny_case.json", resource(Fixtures.TINY_CASE)).value();
        var byId = new CaseIndex(c);
        assertThat(byId.clue("k_alibi").orElseThrow().source().topic()).isEqualTo(Topic.ALIBI);
        assertThat(byId.clue("k_doc_note").orElseThrow().source().about()).isEqualTo("k_trace");
        assertThat(byId.clue("k_cause").orElseThrow().source().input()).isEqualTo("k_body");
        assertThat(byId.clue("k_confess").orElseThrow().source().contradictionId()).isEqualTo("x_alibi");
        assertThat(byId.clue("k_body").orElseThrow().requires()).isEmpty();
        assertThat(byId.speaker("k_confess")).hasValue("n_culprit");
        assertThat(byId.speaker("k_body")).isEmpty();
    }

    @Test
    void JSON_문법_오류() {
        Parsed<GameMap> parsed = reader.readMap("bad.json",
                new ByteArrayInputStream("{ \"mapId\": ".getBytes(StandardCharsets.UTF_8)));
        assertThat(parsed.ok()).isFalse();
        assertThat(codes(parsed.issues())).containsExactly(IssueCode.PARSE_ERROR);
    }

    @Test
    void 필수_필드가_없으면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyMapTree();
        tree.remove("rooms");
        Parsed<GameMap> parsed = reader.readMap("t.json", json(tree));
        assertThat(parsed.ok()).isFalse();
        assertThat(codes(parsed.issues())).containsExactly(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void id_형식이_틀리면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyMapTree();
        tree.put("mapId", "Tiny Map");
        assertThat(codes(reader.readMap("t.json", json(tree)).issues())).containsExactly(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void 알_수_없는_필드는_스키마_위반() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        clue(tree, "k_body").put("requirse", "k_cause"); // 오타
        assertThat(codes(reader.readCase("t.json", json(tree)).issues())).contains(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void POINT_출처에_pointId가_없으면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        ((ObjectNode) clue(tree, "k_body").get("source")).remove("pointId");
        assertThat(codes(reader.readCase("t.json", json(tree)).issues())).contains(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void TALK_출처에_topic과_about을_같이_쓰면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        ((ObjectNode) clue(tree, "k_alibi").get("source")).put("about", "k_body");
        assertThat(codes(reader.readCase("t.json", json(tree)).issues())).contains(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void 없는_질문_주제는_스키마_위반() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        ((ObjectNode) clue(tree, "k_alibi").get("source")).put("topic", "WEATHER");
        assertThat(codes(reader.readCase("t.json", json(tree)).issues())).contains(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void 반론의_증거가_비어_있으면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        ((ObjectNode) tree.get("truth").get("rebuttals").get(0)).set("evidence", Fixtures.strings());
        assertThat(codes(reader.readCase("t.json", json(tree)).issues())).contains(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void 방_배치가_없으면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyMapTree();
        Fixtures.room(tree, "r_mid").remove("layout");
        assertThat(codes(reader.readMap("t.json", json(tree)).issues())).containsExactly(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void 수사관_말투가_없으면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyMapTree();
        ((ObjectNode) tree.get("investigators").get(0)).remove("persona");
        assertThat(codes(reader.readMap("t.json", json(tree)).issues())).containsExactly(IssueCode.SCHEMA_VIOLATION);
    }
}

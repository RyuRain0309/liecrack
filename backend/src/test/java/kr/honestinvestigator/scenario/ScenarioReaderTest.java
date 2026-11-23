package kr.honestinvestigator.scenario;

import static kr.honestinvestigator.scenario.Fixtures.clue;
import static kr.honestinvestigator.scenario.Fixtures.codes;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.model.SourceType;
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
        assertThat(map.playerCount()).isEqualTo(5);
        assertThat(map.rooms()).hasSize(8);
        assertThat(map.rooms().stream().mapToInt(r -> r.investigationPoints().size()).sum()).isEqualTo(21);
    }

    @Test
    void 샘플_사건은_스키마를_통과하고_레코드로_변환된다() {
        for (String id : new String[] {"case_001", "case_002"}) {
            Parsed<CaseFile> parsed = reader.readCase(id + ".json", resource("scenarios/cases/" + id + ".json"));
            assertThat(parsed.issues()).as(id).isEmpty();
            CaseFile c = parsed.value();
            assertThat(c.caseId()).isEqualTo(id);
            assertThat(c.clues()).isNotEmpty();
            assertThat(c.clues()).anyMatch(clue -> clue.source().type() == SourceType.NPC);
            assertThat(c.clues()).anyMatch(clue -> !clue.requires().isEmpty());
            assertThat(c.clues()).anyMatch(clue -> clue.isRedHerring());
        }
    }

    @Test
    void 생략된_선택_필드는_기본값이_된다() {
        Parsed<CaseFile> parsed = reader.readCase("tiny_case.json", resource(Fixtures.TINY_CASE));
        var k1 = parsed.value().clues().getFirst();
        assertThat(k1.requires()).isEmpty();
        assertThat(k1.fromRound()).isEqualTo(1);
        assertThat(k1.isRedHerring()).isFalse();
        assertThat(parsed.value().suspects().getFirst().lies()).isEmpty();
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
        clue(tree, "k1").put("revealTo", "job_a"); // 오타
        assertThat(codes(reader.readCase("t.json", json(tree)).issues())).contains(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void POINT_출처에_pointId가_없으면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        ((ObjectNode) clue(tree, "k1").get("source")).remove("pointId");
        assertThat(codes(reader.readCase("t.json", json(tree)).issues())).contains(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void 공개_직업이_비어_있으면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        clue(tree, "k1").set("revealedTo", Fixtures.strings());
        assertThat(codes(reader.readCase("t.json", json(tree)).issues())).contains(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void 방_배치가_없으면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyMapTree();
        Fixtures.room(tree, "r_mid").remove("layout");
        assertThat(codes(reader.readMap("t.json", json(tree)).issues())).containsExactly(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void 직업_질문이_없으면_스키마_위반() {
        ObjectNode tree = Fixtures.tinyMapTree();
        ((ObjectNode) tree.get("jobs").get(0)).remove("interview");
        assertThat(codes(reader.readMap("t.json", json(tree)).issues())).containsExactly(IssueCode.SCHEMA_VIOLATION);
    }

    @Test
    void 샘플_맵의_직업_질문과_방_배치를_읽는다() {
        GameMap map = reader.readMap("cruise_01.json", resource("scenarios/maps/cruise_01.json")).value();
        assertThat(map.jobs()).allSatisfy(j -> assertThat(j.interview().label()).isNotBlank());
        assertThat(map.cols()).isEqualTo(12);
        assertThat(map.rows()).isEqualTo(9);
    }
}

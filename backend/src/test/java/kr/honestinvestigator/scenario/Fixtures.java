package kr.honestinvestigator.scenario;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.validation.IssueCode;
import kr.honestinvestigator.scenario.validation.ValidationIssue;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 테스트 픽스처. 유효한 최소 맵/사건(fixtures/tiny)을 JSON 트리로 읽어
 * 테스트마다 한 군데만 망가뜨린 뒤 레코드로 바꿔 검증기에 넣는다.
 */
public final class Fixtures {

    public static final String TINY_MAP = "fixtures/tiny/maps/tiny_map.json";
    public static final String TINY_CASE = "fixtures/tiny/cases/tiny_case.json";

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private Fixtures() {
    }

    public static ObjectNode tree(String resource) {
        try (InputStream in = Fixtures.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalArgumentException("리소스 없음: " + resource);
            }
            return (ObjectNode) MAPPER.readTree(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static ObjectNode tinyMapTree() {
        return tree(TINY_MAP);
    }

    public static ObjectNode tinyCaseTree() {
        return tree(TINY_CASE);
    }

    public static GameMap toMap(JsonNode tree) {
        return MAPPER.treeToValue(tree, GameMap.class);
    }

    public static CaseFile toCase(JsonNode tree) {
        return MAPPER.treeToValue(tree, CaseFile.class);
    }

    public static GameMap tinyMap() {
        return toMap(tinyMapTree());
    }

    /** 배열에서 idField 값이 id인 객체를 찾는다. */
    public static ObjectNode byId(JsonNode array, String idField, String id) {
        for (JsonNode node : array) {
            if (id.equals(node.get(idField).asString())) {
                return (ObjectNode) node;
            }
        }
        throw new IllegalArgumentException("id 없음: " + id);
    }

    public static ObjectNode clue(ObjectNode caseTree, String clueId) {
        return byId(caseTree.get("clues"), "clueId", clueId);
    }

    public static ObjectNode contradiction(ObjectNode caseTree, String contradictionId) {
        return byId(caseTree.get("contradictions"), "contradictionId", contradictionId);
    }

    public static CaseFile tinyCase() {
        return toCase(tinyCaseTree());
    }

    public static ObjectNode room(ObjectNode mapTree, String roomId) {
        return byId(mapTree.get("rooms"), "roomId", roomId);
    }

    public static ArrayNode strings(String... values) {
        ArrayNode array = MAPPER.createArrayNode();
        for (String v : values) {
            array.add(v);
        }
        return array;
    }

    public static Set<IssueCode> codes(List<ValidationIssue> issues) {
        Set<IssueCode> codes = EnumSet.noneOf(IssueCode.class);
        issues.forEach(i -> codes.add(i.code()));
        return codes;
    }
}

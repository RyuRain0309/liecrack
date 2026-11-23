package kr.honestinvestigator.scenario;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.validation.IssueCode;
import kr.honestinvestigator.scenario.validation.ValidationIssue;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 맵/사건 JSON을 읽는다. 순서: JSON 문법 → JSON Schema(구조) → Java 레코드 변환.
 * 참조 무결성/풀이 가능성은 여기서 보지 않고 validation 패키지가 담당한다.
 */
public final class ScenarioReader {

    public static final String MAP_SCHEMA = "scenarios/schema/map.schema.json";
    public static final String CASE_SCHEMA = "scenarios/schema/case.schema.json";

    private final JsonMapper mapper = JsonMapper.builder()
            // 알 수 없는 필드는 스키마(additionalProperties: false)가 먼저 잡는다
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();
    private final Schema mapSchema;
    private final Schema caseSchema;

    public ScenarioReader() {
        SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
        this.mapSchema = loadSchema(registry, MAP_SCHEMA);
        this.caseSchema = loadSchema(registry, CASE_SCHEMA);
    }

    public Parsed<GameMap> readMap(String source, InputStream in) {
        return read(source, in, mapSchema, GameMap.class);
    }

    public Parsed<CaseFile> readCase(String source, InputStream in) {
        return read(source, in, caseSchema, CaseFile.class);
    }

    private <T> Parsed<T> read(String source, InputStream in, Schema schema, Class<T> type) {
        JsonNode tree;
        try {
            tree = mapper.readTree(in);
        } catch (JacksonException e) {
            return failed(source, new ValidationIssue(IssueCode.PARSE_ERROR, "$", e.getOriginalMessage()));
        }
        List<Error> errors = schema.validate(tree);
        if (!errors.isEmpty()) {
            List<ValidationIssue> issues = errors.stream()
                    .map(e -> new ValidationIssue(IssueCode.SCHEMA_VIOLATION,
                            e.getInstanceLocation().toString(), e.getMessage()))
                    .toList();
            return new Parsed<>(source, null, issues);
        }
        return new Parsed<>(source, mapper.treeToValue(tree, type), List.of());
    }

    private static <T> Parsed<T> failed(String source, ValidationIssue issue) {
        return new Parsed<>(source, null, List.of(issue));
    }

    private static Schema loadSchema(SchemaRegistry registry, String resource) {
        try (InputStream in = ScenarioReader.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("스키마 파일 없음: " + resource);
            }
            return registry.getSchema(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

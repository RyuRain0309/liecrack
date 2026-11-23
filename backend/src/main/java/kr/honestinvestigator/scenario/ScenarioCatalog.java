package kr.honestinvestigator.scenario;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.validation.CaseValidator;
import kr.honestinvestigator.scenario.validation.IssueCode;
import kr.honestinvestigator.scenario.validation.MapValidator;
import kr.honestinvestigator.scenario.validation.ValidationIssue;

/** 읽어 들인 맵/사건 전체를 검증하고 보관한다. Spring 의존 없음. */
public final class ScenarioCatalog {

    private final Map<String, GameMap> maps = new LinkedHashMap<>();
    private final Map<String, CaseFile> cases = new LinkedHashMap<>();
    private final Map<String, List<ValidationIssue>> issuesBySource = new LinkedHashMap<>();

    private ScenarioCatalog() {
    }

    public static ScenarioCatalog build(List<Parsed<GameMap>> parsedMaps, List<Parsed<CaseFile>> parsedCases) {
        ScenarioCatalog catalog = new ScenarioCatalog();
        MapValidator mapValidator = new MapValidator();
        CaseValidator caseValidator = new CaseValidator();

        for (Parsed<GameMap> p : parsedMaps) {
            List<ValidationIssue> issues = new ArrayList<>(p.issues());
            if (p.ok()) {
                GameMap map = p.value();
                if (catalog.maps.containsKey(map.mapId())) {
                    issues.add(duplicate("mapId", map.mapId()));
                } else {
                    catalog.maps.put(map.mapId(), map);
                    issues.addAll(mapValidator.validate(map));
                }
            }
            catalog.issuesBySource.put(p.source(), issues);
        }
        for (Parsed<CaseFile> p : parsedCases) {
            List<ValidationIssue> issues = new ArrayList<>(p.issues());
            if (p.ok()) {
                CaseFile c = p.value();
                if (catalog.cases.containsKey(c.caseId())) {
                    issues.add(duplicate("caseId", c.caseId()));
                } else {
                    catalog.cases.put(c.caseId(), c);
                    issues.addAll(caseValidator.validate(c, catalog.maps.get(c.mapId())));
                }
            }
            catalog.issuesBySource.put(p.source(), issues);
        }
        return catalog;
    }

    private static ValidationIssue duplicate(String field, String id) {
        return new ValidationIssue(IssueCode.CATALOG_DUPLICATE_ID, field, "다른 파일에 이미 '%s'가 있음".formatted(id));
    }

    public Map<String, GameMap> maps() {
        return Collections.unmodifiableMap(maps);
    }

    public Map<String, CaseFile> cases() {
        return Collections.unmodifiableMap(cases);
    }

    /** 파일 이름 → 이슈 목록 (이슈 없는 파일도 포함). */
    public Map<String, List<ValidationIssue>> issuesBySource() {
        return Collections.unmodifiableMap(issuesBySource);
    }

    public boolean hasErrors() {
        return issuesBySource.values().stream().flatMap(List::stream).anyMatch(ValidationIssue::isError);
    }

    /** 이슈가 있는 파일만 모아 사람이 읽기 좋은 리포트로 만든다. */
    public String formatReport() {
        StringBuilder sb = new StringBuilder();
        issuesBySource.forEach((source, issues) -> {
            if (!issues.isEmpty()) {
                sb.append(source).append('\n');
                issues.forEach(i -> sb.append("  ").append(i).append('\n'));
            }
        });
        return sb.toString();
    }
}

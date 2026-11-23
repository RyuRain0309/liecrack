package kr.honestinvestigator.web;

import java.util.List;
import kr.honestinvestigator.scenario.ScenarioRegistry;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.GameMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 사건 선택 목록. meta와 맵 이름, 직업 목록만 공개한다. */
@RestController
public class CaseController {

    private final ScenarioRegistry scenarios;

    public CaseController(ScenarioRegistry scenarios) {
        this.scenarios = scenarios;
    }

    public record CaseSummary(
            String caseId,
            String title,
            String summary,
            int difficulty,
            int estMinutes,
            int rounds,
            String mapName,
            int playerCount,
            List<JobOption> jobs) {
    }

    /** 혼자 하기에서 고를 수 있는 직업. */
    public record JobOption(String jobId, String name, String description) {
    }

    @GetMapping("/api/cases")
    public List<CaseSummary> list() {
        return scenarios.cases().values().stream().map(this::summary).toList();
    }

    private CaseSummary summary(CaseFile c) {
        GameMap map = scenarios.maps().get(c.mapId());
        var m = c.meta();
        return new CaseSummary(c.caseId(), m.title(), m.summary(), m.difficulty(), m.estMinutes(), m.rounds(),
                map.name(), map.playerCount(),
                map.jobs().stream().map(j -> new JobOption(j.jobId(), j.name(), j.description())).toList());
    }
}

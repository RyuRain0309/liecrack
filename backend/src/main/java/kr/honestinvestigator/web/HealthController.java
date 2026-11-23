package kr.honestinvestigator.web;

import kr.honestinvestigator.scenario.ScenarioRegistry;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 서버/시나리오 로드 상태 확인용. 사건 내용은 노출하지 않는다. */
@RestController
public class HealthController {

    private final ScenarioRegistry registry;

    public HealthController(ScenarioRegistry registry) {
        this.registry = registry;
    }

    @GetMapping("/api/health")
    public HealthResponse health() {
        return new HealthResponse("UP", registry.maps().size(), registry.cases().size());
    }

    public record HealthResponse(String status, int maps, int cases) {
    }
}

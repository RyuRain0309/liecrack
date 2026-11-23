package kr.honestinvestigator.scenario;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.GameMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * 서버 기동 시 {@code <location>/maps/*.json}, {@code <location>/cases/*.json}을 읽고 검증한다.
 * ERROR가 하나라도 있으면 기동을 실패시킨다(잘못된 사건 데이터로 게임이 열리지 않도록).
 */
@Component
public class ScenarioRegistry {

    private static final Logger log = LoggerFactory.getLogger(ScenarioRegistry.class);

    private final ScenarioCatalog catalog;

    public ScenarioRegistry(@Value("${scenarios.location:classpath*:scenarios}") String location) {
        this.catalog = load(location);
        if (catalog.hasErrors()) {
            throw new IllegalStateException("시나리오 검증 실패 (" + location + "):\n" + catalog.formatReport());
        }
        String report = catalog.formatReport();
        if (!report.isEmpty()) {
            log.warn("시나리오 검증 경고:\n{}", report);
        }
        if (catalog.maps().isEmpty() || catalog.cases().isEmpty()) {
            log.warn("시나리오가 비어 있음 ({}): scenarios.location 설정을 확인하세요", location);
        }
        log.info("시나리오 로드 완료: 맵 {}개, 사건 {}개", catalog.maps().size(), catalog.cases().size());
    }

    public static ScenarioCatalog load(String location) {
        ScenarioReader reader = new ScenarioReader();
        return ScenarioCatalog.build(
                readAll(location + "/maps/*.json", reader::readMap),
                readAll(location + "/cases/*.json", reader::readCase));
    }

    private static <T> List<Parsed<T>> readAll(String pattern, BiFunction<String, InputStream, Parsed<T>> read) {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources(pattern);
            return Arrays.stream(resources)
                    .sorted(Comparator.comparing(Resource::getFilename))
                    .map(r -> {
                        try (InputStream in = r.getInputStream()) {
                            return read.apply(r.getFilename(), in);
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    })
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("시나리오 파일 목록을 읽을 수 없음: " + pattern, e);
        }
    }

    public Map<String, GameMap> maps() {
        return catalog.maps();
    }

    public Map<String, CaseFile> cases() {
        return catalog.cases();
    }
}

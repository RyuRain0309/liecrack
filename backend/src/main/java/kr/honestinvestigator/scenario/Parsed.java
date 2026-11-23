package kr.honestinvestigator.scenario;

import java.util.List;
import kr.honestinvestigator.scenario.validation.ValidationIssue;

/**
 * 파일 하나를 읽은 결과. 문법/스키마 오류가 있으면 {@code value}는 null.
 *
 * @param source 파일 이름(로그/리포트용)
 */
public record Parsed<T>(String source, T value, List<ValidationIssue> issues) {

    public Parsed {
        issues = List.copyOf(issues);
    }

    public boolean ok() {
        return value != null;
    }
}

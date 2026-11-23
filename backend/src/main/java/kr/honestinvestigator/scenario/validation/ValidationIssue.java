package kr.honestinvestigator.scenario.validation;

/**
 * 검증 이슈 하나.
 *
 * @param path    문제 위치. 예: {@code clues[c_needle_mark].revealedTo}
 * @param message 사람이 읽는 설명
 */
public record ValidationIssue(IssueCode code, String path, String message) {

    public Severity severity() {
        return code.severity();
    }

    public boolean isError() {
        return severity() == Severity.ERROR;
    }

    @Override
    public String toString() {
        return "[%s] %s @ %s: %s".formatted(severity(), code, path, message);
    }
}

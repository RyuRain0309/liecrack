package kr.honestinvestigator.game;

public class GameRuleException extends RuntimeException {

    private final RuleViolation violation;

    public GameRuleException(RuleViolation violation, String message) {
        super(message);
        this.violation = violation;
    }

    public RuleViolation violation() {
        return violation;
    }
}

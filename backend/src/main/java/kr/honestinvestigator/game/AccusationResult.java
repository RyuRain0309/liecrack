package kr.honestinvestigator.game;

/** 최종 지목 결과. 범인을 맞히면 수사팀 승리, 동기/수법은 보너스. */
public record AccusationResult(
        String culpritNpcId,
        String motiveId,
        String methodId,
        boolean culpritCorrect,
        boolean motiveCorrect,
        boolean methodCorrect) {

    public boolean investigatorsWin() {
        return culpritCorrect;
    }

    public int bonusCount() {
        return (motiveCorrect ? 1 : 0) + (methodCorrect ? 1 : 0);
    }
}

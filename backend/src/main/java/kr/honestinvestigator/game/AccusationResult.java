package kr.honestinvestigator.game;

/** 최종 지목 결과. 범인을 맞히면 수사팀 승리, 동기·수법·내부자는 보너스. */
public record AccusationResult(
        String culpritNpcId,
        String motiveId,
        String methodId,
        String insiderJobId,
        boolean culpritCorrect,
        boolean motiveCorrect,
        boolean methodCorrect,
        boolean insiderCorrect) {

    public static final int MAX_BONUS = 3;

    public boolean investigatorsWin() {
        return culpritCorrect;
    }

    public int bonusCount() {
        return (motiveCorrect ? 1 : 0) + (methodCorrect ? 1 : 0) + (insiderCorrect ? 1 : 0);
    }
}

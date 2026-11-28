package kr.honestinvestigator.game;

/** 게임 결과. */
/** @param presentations 최후의 반론에서 증거를 내민 횟수 */
public record Verdict(Ending ending, String accusedNpcId, int presentations) {

    public enum Ending {
        /** 범인을 지목하고 기회·수단·동기를 모두 입증했다 */
        SOLVED,
        /** 범인이 아닌 사람을 지목해 맞서다가 신뢰도를 모두 잃었다 */
        WRONG_CULPRIT,
        /** 헛짚기를 거듭해 신뢰도를 모두 잃었다(조사 중이거나 범인과 맞서던 중) */
        CREDIBILITY_LOST
    }

    public boolean solved() {
        return ending == Ending.SOLVED;
    }
}

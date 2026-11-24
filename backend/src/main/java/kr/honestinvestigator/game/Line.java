package kr.honestinvestigator.game;

import java.util.List;

/**
 * 인물과 나눈 대화 한 줄.
 *
 * @param detective 탐정이 한 말이면 true, 인물이 한 말이면 false
 * @param revealed  이 말로 수첩에 새로 기록된 단서 id
 */
public record Line(boolean detective, String text, List<String> revealed, Mark mark) {

    public enum Mark {
        NONE,
        /** 모순을 깼다 */
        BROKEN,
        /** 헛짚었다(신뢰도 -1) */
        MISS
    }

    public Line {
        revealed = List.copyOf(revealed);
    }

    static Line detective(String text) {
        return new Line(true, text, List.of(), Mark.NONE);
    }

    static Line npc(String text, List<String> revealed, Mark mark) {
        return new Line(false, text, revealed, mark);
    }

    static Line npc(String text) {
        return npc(text, List.of(), Mark.NONE);
    }
}

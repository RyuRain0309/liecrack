package kr.honestinvestigator.game;

/**
 * 최후의 반론에서 오간 말 한 줄. 누구를 지목해도 대결이 시작되고 물러났다가 다른 사람을 지목할 수도 있어서,
 * 말한 사람을 함께 둔다.
 *
 * @param npcId 말한 인물(탐정이면 null)
 * @param mark  반론을 깬 대답(BROKEN), 헛짚은 증거에 받아친 말(MISS)
 * @param claim 지목당한 사람이 내세운 반론(지목당했을 때, 반론이 깨지고 다음 반론으로 넘어갈 때)
 */
public record ConfrontLine(String npcId, String text, Line.Mark mark, boolean claim) {

    public boolean detective() {
        return npcId == null;
    }

    static ConfrontLine byDetective(String text) {
        return new ConfrontLine(null, text, Line.Mark.NONE, false);
    }

    static ConfrontLine by(String npcId, String text, Line.Mark mark) {
        return new ConfrontLine(npcId, text, mark, false);
    }

    static ConfrontLine by(String npcId, String text) {
        return by(npcId, text, Line.Mark.NONE);
    }

    static ConfrontLine claimBy(String npcId, String text) {
        return new ConfrontLine(npcId, text, Line.Mark.NONE, true);
    }

    ConfrontLine withText(String text) {
        return new ConfrontLine(npcId, text, mark, claim);
    }
}

package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 단서 하나. 수첩에 기록되고, 증거로 내밀 수 있다.
 *
 * @param title    증거 목록에 보일 짧은 이름. 예: "로비 CCTV 22:38~22:58"
 * @param text     본문. 증언이면 따옴표 없이 인물의 말만 쓴다
 * @param requires 이 단서들을 모두 수첩에 가지고 있어야 얻을 수 있다
 */
public record Clue(
        String clueId,
        ClueKind kind,
        String title,
        String text,
        ClueSource source,
        List<String> requires) {

    public Clue {
        requires = Lists.orEmpty(requires);
    }

    public boolean isTestimony() {
        return kind == ClueKind.TESTIMONY;
    }
}

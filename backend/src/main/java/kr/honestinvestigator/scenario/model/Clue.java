package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 단서 하나. 수첩에 기록되고, 증거로 내밀 수 있다.
 *
 * @param title    증거 목록에 보일 짧은 이름. 예: "로비 CCTV 22:38~22:58"
 * @param text     본문. 증언이면 따옴표 없이 인물의 말만 쓴다
 * @param requires 이 단서들을 모두 수첩에 가지고 있어야 얻을 수 있다
 * @param before   조사 지점 단서만. 아직 얻을 수 없을 때 그곳을 조사하면 보이는 모호한 문장(무엇인지 모르겠다는 느낌).
 *                 정답을 말하지 않는다
 * @param found    조사 지점 단서만. 얻는 순간 본문 앞에 붙는 발견 장면(왜 이제야 보이는지)
 */
public record Clue(
        String clueId,
        ClueKind kind,
        String title,
        String text,
        ClueSource source,
        List<String> requires,
        String before,
        String found) {

    public Clue {
        requires = Lists.orEmpty(requires);
    }

    public boolean isTestimony() {
        return kind == ClueKind.TESTIMONY;
    }
}

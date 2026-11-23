package kr.honestinvestigator.game;

import java.util.List;

/** 행동 하나의 결과. text는 같은 내용으로 로그에도 남는다. */
public record ActionResult(String text, List<String> newClueIds) {

    public ActionResult {
        newClueIds = List.copyOf(newClueIds);
    }
}

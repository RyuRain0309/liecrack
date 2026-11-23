package kr.honestinvestigator.scenario.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * @param falseText 내부자가 리포트에서 이 단서를 거짓으로 공유할 때 쓰는 거짓 버전(선택). 그럴듯하게, 다른 사람을 가리키게 쓴다.
 */
public record Clue(
        String clueId,
        ClueSource source,
        List<String> revealedTo,
        String text,
        Unlock unlock,
        String pointsTo,
        @JsonProperty("isRedHerring") Boolean isRedHerring,
        String falseText) {

    public Clue {
        revealedTo = Lists.orEmpty(revealedTo);
        // 생략 시 false
        isRedHerring = Boolean.TRUE.equals(isRedHerring);
    }

    public boolean hasFalseVersion() {
        return falseText != null && !falseText.isBlank();
    }

    /** 선행 단서 id 목록(없으면 빈 리스트). */
    public List<String> requires() {
        return unlock == null ? List.of() : unlock.requires();
    }

    /** 조사 가능해지는 첫 라운드(기본 1). */
    public int fromRound() {
        return unlock == null || unlock.fromRound() == null ? 1 : unlock.fromRound();
    }
}

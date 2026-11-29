package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 사건 파일. 서버 전용 데이터이며 클라이언트에는 {@link CaseMeta}, {@code intro}, 용의자 공개 프로필과
 * 플레이어가 실제로 얻은 단서만 보낸다.
 */
public record CaseFile(
        String caseId,
        String mapId,
        CaseMeta meta,
        String intro,
        Victim victim,
        List<Suspect> suspects,
        List<Clue> clues,
        List<Reply> replies,
        List<Contradiction> contradictions,
        Truth truth) {

    public CaseFile {
        suspects = Lists.orEmpty(suspects);
        clues = Lists.orEmpty(clues);
        replies = Lists.orEmpty(replies);
        contradictions = Lists.orEmpty(contradictions);
    }
}

package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 사건 파일. 서버 전용 데이터이며 클라이언트에는 {@link CaseMeta}와 {@code intro}만 공개한다.
 */
public record CaseFile(
        String caseId,
        String mapId,
        CaseMeta meta,
        String intro,
        Victim victim,
        List<Suspect> suspects,
        Truth truth,
        List<Choice> motiveOptions,
        List<Choice> methodOptions,
        List<Clue> clues,
        List<String> solutionPath) {

    public CaseFile {
        suspects = Lists.orEmpty(suspects);
        motiveOptions = Lists.orEmpty(motiveOptions);
        methodOptions = Lists.orEmpty(methodOptions);
        clues = Lists.orEmpty(clues);
        solutionPath = Lists.orEmpty(solutionPath);
    }
}

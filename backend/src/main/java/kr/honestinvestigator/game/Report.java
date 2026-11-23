package kr.honestinvestigator.game;

import java.util.List;

/** 라운드 끝에 공개된 한 직업의 리포트(공유한 단서 목록). */
public record Report(int round, String jobId, List<String> clueIds) {

    public Report {
        clueIds = List.copyOf(clueIds);
    }
}

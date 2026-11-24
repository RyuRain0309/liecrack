package kr.honestinvestigator.game;

import java.util.List;

/** 탐정의 행동 기록 한 줄(이동, 조사, 모순, 추궁). */
public record LogEntry(String text, List<String> clueIds) {

    public LogEntry {
        clueIds = List.copyOf(clueIds);
    }
}

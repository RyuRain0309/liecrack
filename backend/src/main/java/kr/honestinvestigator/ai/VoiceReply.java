package kr.honestinvestigator.ai;

import java.util.List;

/** @param reveal 이번 대답으로 털어놓은 말의 id(요청의 revealable 중에서) */
public record VoiceReply(String text, List<String> reveal) {

    public VoiceReply {
        reveal = List.copyOf(reveal);
    }
}

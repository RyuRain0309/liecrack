package kr.honestinvestigator.ai;

/** 인물을 연기해 자유 질문에 답한다. */
public interface NpcVoice {

    /** 자유 질문을 쓸 수 있는지(키가 설정됐는지). */
    boolean available();

    VoiceReply reply(VoiceRequest request);

    /** AI를 쓰지 않을 때. 자유 질문 버튼이 꺼진다. */
    NpcVoice DISABLED = new NpcVoice() {
        @Override
        public boolean available() {
            return false;
        }

        @Override
        public VoiceReply reply(VoiceRequest request) {
            throw new VoiceException("AI가 연결되지 않았다");
        }
    };
}

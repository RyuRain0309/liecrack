package kr.honestinvestigator.ai;

/** AI가 대답하지 못했다(네트워크, 인증, 거절, 형식 오류). */
public class VoiceException extends RuntimeException {

    public VoiceException(String message, Throwable cause) {
        super(message, cause);
    }

    public VoiceException(String message) {
        super(message);
    }
}

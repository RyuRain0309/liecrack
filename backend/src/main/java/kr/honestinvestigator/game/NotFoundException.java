package kr.honestinvestigator.game;

/** 없는 게임/사건 id. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}

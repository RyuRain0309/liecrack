package kr.liecrack.web;

/** 같은 IP가 짧은 시간에 너무 많이 요청했다(429). */
public class TooManyRequestsException extends RuntimeException {

    public TooManyRequestsException(String message) {
        super(message);
    }
}

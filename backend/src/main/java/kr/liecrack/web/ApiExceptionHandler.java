package kr.liecrack.web;

import kr.liecrack.game.GameRuleException;
import kr.liecrack.game.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    /** @param code 규칙 위반 코드(RuleViolation) 또는 NOT_FOUND / BAD_REQUEST / RATE_LIMITED */
    public record ErrorResponse(String code, String message) {
    }

    @ExceptionHandler(GameRuleException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse rule(GameRuleException e) {
        return new ErrorResponse(e.violation().name(), e.getMessage());
    }

    @ExceptionHandler(TooManyRequestsException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public ErrorResponse tooMany(TooManyRequestsException e) {
        return new ErrorResponse("RATE_LIMITED", e.getMessage());
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse notFound(NotFoundException e) {
        return new ErrorResponse("NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse unreadable(HttpMessageNotReadableException e) {
        return new ErrorResponse("BAD_REQUEST", "요청 본문을 읽을 수 없음");
    }
}

package kr.honestinvestigator.game;

/**
 * 자유 질문 제한.
 *
 * @param maxCallsPerGame  한 판에서 보낼 수 있는 자유 질문 수(비용 상한)
 * @param maxMessageLength 질문 한 번의 최대 글자 수
 * @param historyLines     AI에 함께 보내는 최근 대화 줄 수
 */
public record ChatLimits(int maxCallsPerGame, int maxMessageLength, int historyLines) {
}

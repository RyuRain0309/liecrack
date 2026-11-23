package kr.honestinvestigator.scenario.model;

/**
 * 직업이 인물에게 말을 거는 방식.
 *
 * @param label    대화 버튼 문구. 예: "알리바이 추궁"
 * @param question 그 직업이 묻는 말(사건과 무관한 일반 질문). 예: "사건이 일어난 시각에 어디서 무엇을 하고 계셨습니까?"
 */
public record Interview(String label, String question) {
}

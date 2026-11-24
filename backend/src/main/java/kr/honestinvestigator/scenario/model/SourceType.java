package kr.honestinvestigator.scenario.model;

public enum SourceType {
    /** 조사 지점을 살펴서 얻는다 */
    POINT,
    /** 인물에게 주제(topic)나 수첩의 단서(about)를 물어서 얻는다 */
    TALK,
    /** 동료 수사관에게 단서(input)를 감정 의뢰해서 얻는다 */
    ANALYSIS,
    /** 모순(contradictionId)을 깨면 용의자가 털어놓는다 */
    BREAK
}

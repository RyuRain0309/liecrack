package kr.honestinvestigator.scenario.validation;

public enum Severity {
    /** 저장/로드 불가. 서버 기동이 실패한다. */
    ERROR,
    /** 플레이는 가능하지만 밸런스 점검이 필요. */
    WARNING
}

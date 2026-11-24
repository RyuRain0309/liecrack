package kr.honestinvestigator.scenario.model;

public enum ProofSlot {
    OPPORTUNITY("기회"),
    MEANS("수단"),
    MOTIVE("동기");

    private final String label;

    ProofSlot(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}

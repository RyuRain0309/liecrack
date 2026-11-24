package kr.honestinvestigator.scenario.model;

import java.util.List;

/** 최종 추궁에서 칸마다 받아 주는 단서 id. 칸마다 하나를 내밀면 된다. */
public record Proof(List<String> opportunity, List<String> means, List<String> motive) {

    public Proof {
        opportunity = Lists.orEmpty(opportunity);
        means = Lists.orEmpty(means);
        motive = Lists.orEmpty(motive);
    }

    public List<String> accepted(ProofSlot slot) {
        return switch (slot) {
            case OPPORTUNITY -> opportunity;
            case MEANS -> means;
            case MOTIVE -> motive;
        };
    }
}

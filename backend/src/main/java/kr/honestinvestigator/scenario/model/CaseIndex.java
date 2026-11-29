package kr.honestinvestigator.scenario.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** 사건 데이터를 id로 찾기 위한 색인. 중복 id는 처음 것만 쓴다(중복 자체는 검증기가 보고). */
public final class CaseIndex {

    private final CaseFile caseFile;
    private final Map<String, Clue> clues = new LinkedHashMap<>();
    private final Map<String, Contradiction> contradictions = new LinkedHashMap<>();
    private final Map<String, Contradiction> byStatement = new LinkedHashMap<>();
    private final Map<String, Suspect> suspects = new LinkedHashMap<>();
    private final Map<String, Reply> replies = new LinkedHashMap<>();

    public CaseIndex(CaseFile caseFile) {
        this.caseFile = caseFile;
        caseFile.clues().forEach(c -> clues.putIfAbsent(c.clueId(), c));
        caseFile.contradictions().forEach(x -> {
            contradictions.putIfAbsent(x.contradictionId(), x);
            byStatement.putIfAbsent(x.statementId(), x);
        });
        caseFile.suspects().forEach(s -> suspects.putIfAbsent(s.npcId(), s));
        caseFile.replies().forEach(r -> replies.putIfAbsent(replyKey(r.npcId(), r.topic()), r));
    }

    private static String replyKey(String npcId, Topic topic) {
        return npcId + "/" + topic;
    }

    public CaseFile caseFile() {
        return caseFile;
    }

    public Optional<Clue> clue(String clueId) {
        return Optional.ofNullable(clues.get(clueId));
    }

    public Map<String, Clue> clues() {
        return clues;
    }

    public Optional<Contradiction> contradiction(String contradictionId) {
        return Optional.ofNullable(contradictions.get(contradictionId));
    }

    /** 이 증언을 대상으로 하는 모순. */
    public Optional<Contradiction> contradictionOn(String statementId) {
        return Optional.ofNullable(byStatement.get(statementId));
    }

    public Optional<Suspect> suspect(String npcId) {
        return Optional.ofNullable(suspects.get(npcId));
    }

    /** 이 인물이 이 기본 질문에 단서 없이 하는 대답. */
    public Optional<Reply> reply(String npcId, Topic topic) {
        return Optional.ofNullable(replies.get(replyKey(npcId, topic)));
    }

    /** 모순을 깨면 털어놓는 단서들(데이터 순서). */
    public List<Clue> confessions(String contradictionId) {
        List<Clue> out = new ArrayList<>();
        for (Clue c : clues.values()) {
            if (c.source().type() == SourceType.BREAK && contradictionId.equals(c.source().contradictionId())) {
                out.add(c);
            }
        }
        return out;
    }

    /**
     * 단서를 말한 인물. TALK는 그 인물, BREAK는 깨진 증언을 한 인물. 물증이면 empty.
     */
    public Optional<String> speaker(String clueId) {
        return speaker(clueId, new HashSet<>());
    }

    private Optional<String> speaker(String clueId, Set<String> seen) {
        Clue c = clues.get(clueId);
        if (c == null || !seen.add(clueId)) {
            return Optional.empty();
        }
        return switch (c.source().type()) {
            case TALK -> Optional.ofNullable(c.source().npcId());
            case BREAK -> contradiction(c.source().contradictionId())
                    .flatMap(x -> speaker(x.statementId(), seen));
            default -> Optional.empty();
        };
    }
}

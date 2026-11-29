package kr.honestinvestigator.scenario.validation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.CaseIndex;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.ClueSource;
import kr.honestinvestigator.scenario.model.Contradiction;
import kr.honestinvestigator.scenario.model.Defense;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.model.InvestigationPoint;
import kr.honestinvestigator.scenario.model.Rebuttal;
import kr.honestinvestigator.scenario.model.Reply;
import kr.honestinvestigator.scenario.model.Room;
import kr.honestinvestigator.scenario.model.SourceType;
import kr.honestinvestigator.scenario.model.Suspect;
import kr.honestinvestigator.scenario.model.TimelineEvent;
import kr.honestinvestigator.scenario.model.Topic;

/** 사건 검증: 맵과의 참조 무결성 + 풀이 가능성(모든 단서·모순 도달, 입증 가능). */
public final class CaseValidator {

    /**
     * @param map 사건이 참조하는 맵. 없으면 null (CASE_UNKNOWN_MAP 보고 후 중단)
     */
    public List<ValidationIssue> validate(CaseFile c, GameMap map) {
        IssueCollector out = new IssueCollector();
        if (map == null) {
            out.add(IssueCode.CASE_UNKNOWN_MAP, "mapId", "없는 맵 '%s'".formatted(c.mapId()));
            return out.issues();
        }
        Context ctx = new Context(c, map, out);
        ctx.checkSetup();
        ctx.checkClues();
        ctx.checkReplies();
        ctx.checkContradictions();
        CaseSolver solver = CaseSolver.solve(ctx.index, ctx.brokenRefs);
        ctx.checkReachability(solver);
        ctx.checkRebuttals(solver);
        ctx.checkPeople(solver);
        return out.issues();
    }

    private static final class Context {
        private final CaseFile c;
        private final IssueCollector out;
        private final CaseIndex index;

        private final Set<String> roomIds = new HashSet<>();
        private final Map<String, InvestigationPoint> points = new HashMap<>();
        private final Set<String> investigatorIds = new LinkedHashSet<>();
        private final Set<String> suspectIds;
        /** 참조가 깨져 도달 불가로 따로 보고할 필요가 없는 단서/모순. */
        private final Set<String> brokenRefs = new HashSet<>();

        Context(CaseFile c, GameMap map, IssueCollector out) {
            this.c = c;
            this.out = out;
            this.index = new CaseIndex(c);
            for (Room room : map.rooms()) {
                roomIds.add(room.roomId());
                room.investigationPoints().forEach(p -> points.putIfAbsent(p.pointId(), p));
            }
            map.investigators().forEach(i -> investigatorIds.add(i.npcId()));

            out.uniqueIds(c.clues(), Clue::clueId, IssueCode.CASE_DUPLICATE_ID, "clues");
            out.uniqueIds(c.contradictions(), Contradiction::contradictionId, IssueCode.CASE_DUPLICATE_ID,
                    "contradictions");
            suspectIds = out.uniqueIds(c.suspects(), Suspect::npcId, IssueCode.CASE_DUPLICATE_ID, "suspects");
        }

        private boolean isPerson(String npcId) {
            return suspectIds.contains(npcId) || investigatorIds.contains(npcId);
        }

        /** 피해자, 용의자, 범인, 타임라인. */
        void checkSetup() {
            if (!points.containsKey(c.victim().foundAtPointId())) {
                out.add(IssueCode.CASE_UNKNOWN_POINT, "victim.foundAtPointId",
                        "맵에 없는 조사 지점 '%s'".formatted(c.victim().foundAtPointId()));
            }
            for (Suspect s : c.suspects()) {
                if (!roomIds.contains(s.roomId())) {
                    out.add(IssueCode.CASE_UNKNOWN_ROOM, "suspects[%s].roomId".formatted(s.npcId()),
                            "맵에 없는 방 '%s'".formatted(s.roomId()));
                }
                if (investigatorIds.contains(s.npcId())) {
                    out.add(IssueCode.CASE_DUPLICATE_ID, "suspects[%s]".formatted(s.npcId()),
                            "맵의 수사관과 같은 id");
                }
            }
            if (!suspectIds.contains(c.truth().culpritNpcId())) {
                out.add(IssueCode.CASE_UNKNOWN_NPC, "truth.culpritNpcId",
                        "범인 '%s'가 용의자 목록에 없음".formatted(c.truth().culpritNpcId()));
            }
            checkDefenses();
            List<TimelineEvent> timeline = c.truth().timeline();
            for (int i = 0; i < timeline.size(); i++) {
                TimelineEvent e = timeline.get(i);
                if (e.npcId() != null && !isPerson(e.npcId())) {
                    out.add(IssueCode.CASE_UNKNOWN_NPC, "truth.timeline[%d].npcId".formatted(i),
                            "없는 인물 '%s'".formatted(e.npcId()));
                }
                if (e.roomId() != null && !roomIds.contains(e.roomId())) {
                    out.add(IssueCode.CASE_UNKNOWN_ROOM, "truth.timeline[%d].roomId".formatted(i),
                            "맵에 없는 방 '%s'".formatted(e.roomId()));
                }
            }
        }

        /** 단서 출처와 선행 단서. */
        void checkClues() {
            for (Clue clue : c.clues()) {
                String path = "clues[%s]".formatted(clue.clueId());
                checkSource(clue, path + ".source");
                if ((clue.before() != null || clue.found() != null) && clue.source().type() != SourceType.POINT) {
                    out.add(IssueCode.CASE_POINT_TEXT_UNUSED, path, "before/found는 조사 지점 단서에만 쓴다");
                } else if (clue.before() != null && clue.requires().isEmpty()) {
                    out.add(IssueCode.CASE_POINT_TEXT_UNUSED, path + ".before",
                            "선행 단서가 없으면 처음 조사할 때 바로 얻으므로 before가 보일 일이 없다");
                }
                for (String req : clue.requires()) {
                    if (index.clue(req).isEmpty()) {
                        out.add(IssueCode.CASE_UNKNOWN_CLUE, path + ".requires", "없는 단서 '%s'".formatted(req));
                        brokenRefs.add(clue.clueId());
                    }
                }
            }
        }

        private void checkSource(Clue clue, String path) {
            ClueSource s = clue.source();
            switch (s.type()) {
                case POINT -> {
                    if (!points.containsKey(s.pointId())) {
                        out.add(IssueCode.CASE_UNKNOWN_POINT, path + ".pointId",
                                "맵에 없는 조사 지점 '%s'".formatted(s.pointId()));
                        brokenRefs.add(clue.clueId());
                    }
                }
                case TALK -> {
                    requirePerson(clue, s.npcId(), path + ".npcId");
                    if (s.about() != null) {
                        requireClue(clue, s.about(), path + ".about");
                    }
                    if (s.topic() != null && isPerson(s.npcId())
                            && s.topic().forSuspects() != suspectIds.contains(s.npcId())) {
                        out.add(IssueCode.CASE_TOPIC_NOT_FOR_NPC, path + ".topic",
                                "'%s'에게는 %s 주제를 물을 수 없음".formatted(s.npcId(), s.topic()));
                        brokenRefs.add(clue.clueId());
                    }
                }
                case ANALYSIS -> {
                    if (suspectIds.contains(s.npcId())) {
                        out.add(IssueCode.CASE_ANALYST_NOT_INVESTIGATOR, path + ".npcId",
                                "용의자 '%s'에게는 감정을 맡길 수 없음".formatted(s.npcId()));
                        brokenRefs.add(clue.clueId());
                    } else {
                        requirePerson(clue, s.npcId(), path + ".npcId");
                    }
                    requireClue(clue, s.input(), path + ".input");
                }
                case BREAK -> {
                    if (index.contradiction(s.contradictionId()).isEmpty()) {
                        out.add(IssueCode.CASE_UNKNOWN_CONTRADICTION, path + ".contradictionId",
                                "없는 모순 '%s'".formatted(s.contradictionId()));
                        brokenRefs.add(clue.clueId());
                    }
                    if (!clue.requires().isEmpty()) {
                        out.add(IssueCode.CASE_BREAK_CLUE_REQUIRES, "clues[%s].requires".formatted(clue.clueId()),
                                "모순을 깨면 바로 털어놓는 단서에는 requires를 둘 수 없음");
                    }
                }
            }
        }

        private void requirePerson(Clue clue, String npcId, String path) {
            if (!isPerson(npcId)) {
                out.add(IssueCode.CASE_UNKNOWN_NPC, path, "없는 인물 '%s'".formatted(npcId));
                brokenRefs.add(clue.clueId());
            }
        }

        private void requireClue(Clue clue, String clueId, String path) {
            if (index.clue(clueId).isEmpty()) {
                out.add(IssueCode.CASE_UNKNOWN_CLUE, path, "없는 단서 '%s'".formatted(clueId));
                brokenRefs.add(clue.clueId());
            }
        }

        /**
         * 기본 질문 대답: 인물마다 물을 수 있는 주제에는 단서 대답이나 replies가 하나 있어야 한다(없으면 회피 대사로 넘어간다).
         * replies는 그 인물·주제에 단서 대답이 없을 때만 쓰인다.
         */
        void checkReplies() {
            Set<String> seen = new HashSet<>();
            List<Reply> replies = c.replies();
            for (int i = 0; i < replies.size(); i++) {
                Reply r = replies.get(i);
                String path = "replies[%d]".formatted(i);
                if (!isPerson(r.npcId())) {
                    out.add(IssueCode.CASE_UNKNOWN_NPC, path + ".npcId", "없는 인물 '%s'".formatted(r.npcId()));
                    continue;
                }
                if (r.topic().forSuspects() != suspectIds.contains(r.npcId())) {
                    out.add(IssueCode.CASE_TOPIC_NOT_FOR_NPC, path + ".topic",
                            "'%s'에게는 %s 주제를 물을 수 없음".formatted(r.npcId(), r.topic()));
                    continue;
                }
                if (!seen.add(r.npcId() + "/" + r.topic())) {
                    out.add(IssueCode.CASE_REPLY_UNUSED, path,
                            "'%s'의 %s 대답이 이미 있음".formatted(r.npcId(), r.topic()));
                } else if (hasTopicClue(r.npcId(), r.topic())) {
                    out.add(IssueCode.CASE_REPLY_UNUSED, path,
                            "'%s'의 %s에는 단서 대답이 있어 이 대답은 쓰이지 않음".formatted(r.npcId(), r.topic()));
                }
            }
            for (String npcId : suspectIds) {
                checkAnswered(npcId, true, seen);
            }
            for (String npcId : investigatorIds) {
                checkAnswered(npcId, false, seen);
            }
        }

        private void checkAnswered(String npcId, boolean suspect, Set<String> replied) {
            for (Topic t : Topic.forPerson(suspect)) {
                if (!hasTopicClue(npcId, t) && !replied.contains(npcId + "/" + t)) {
                    out.add(IssueCode.CASE_TOPIC_UNANSWERED, "replies",
                            "'%s'에게 %s를 물으면 할 말이 없어 회피 대사로 넘어감".formatted(npcId, t));
                }
            }
        }

        private boolean hasTopicClue(String npcId, Topic topic) {
            return c.clues().stream().anyMatch(x -> x.source().type() == SourceType.TALK
                    && npcId.equals(x.source().npcId()) && x.source().topic() == topic);
        }

        /** 모순: 대상은 용의자의 증언, 증거는 실재하고 자기 자신이 아니며, 같은 증언에 모순은 하나. */
        void checkContradictions() {
            Set<String> targets = new HashSet<>();
            for (Contradiction x : c.contradictions()) {
                String path = "contradictions[%s]".formatted(x.contradictionId());
                Optional<Clue> statement = index.clue(x.statementId());
                if (statement.isEmpty()) {
                    out.add(IssueCode.CASE_UNKNOWN_CLUE, path + ".statementId", "없는 단서 '%s'".formatted(x.statementId()));
                    brokenRefs.add(x.contradictionId());
                } else {
                    Optional<String> speaker = index.speaker(x.statementId());
                    if (!statement.get().isTestimony() || speaker.isEmpty() || !suspectIds.contains(speaker.get())) {
                        out.add(IssueCode.CASE_CONTRADICTION_NOT_SUSPECT_TESTIMONY, path + ".statementId",
                                "'%s'는 용의자의 증언이 아님".formatted(x.statementId()));
                    }
                }
                if (Boolean.TRUE.equals(x.clears())
                        && index.speaker(x.statementId()).filter(c.truth().culpritNpcId()::equals).isPresent()) {
                    out.add(IssueCode.CASE_CULPRIT_CLEARED, path + ".clears", "범인의 혐의를 풀 수는 없음");
                }
                if (!targets.add(x.statementId())) {
                    out.add(IssueCode.CASE_CONTRADICTION_DUPLICATE_TARGET, path + ".statementId",
                            "증언 '%s'를 대상으로 하는 모순이 이미 있음".formatted(x.statementId()));
                }
                for (String e : x.evidence()) {
                    if (index.clue(e).isEmpty()) {
                        out.add(IssueCode.CASE_UNKNOWN_CLUE, path + ".evidence", "없는 단서 '%s'".formatted(e));
                        brokenRefs.add(x.contradictionId());
                    } else if (e.equals(x.statementId())) {
                        out.add(IssueCode.CASE_CONTRADICTION_SELF_EVIDENCE, path + ".evidence",
                                "증언 자신을 증거로 쓸 수 없음");
                    }
                }
            }
        }

        void checkReachability(CaseSolver solver) {
            for (String id : solver.cyclicClues()) {
                out.add(IssueCode.CASE_UNLOCK_CYCLE, "clues[%s]".formatted(id), "선행 단서가 순환함");
            }
            for (Clue clue : index.clues().values()) {
                String id = clue.clueId();
                if (!solver.reachable(id) && !brokenRefs.contains(id) && !solver.cyclicClues().contains(id)) {
                    out.add(IssueCode.CASE_CLUE_UNREACHABLE, "clues[%s]".formatted(id),
                            "선행 단서나 출처 조건을 채울 수 없어 이 단서를 얻을 수 없음");
                }
            }
            for (Contradiction x : c.contradictions()) {
                if (!solver.breakableContradictions().contains(x.contradictionId())
                        && !brokenRefs.contains(x.contradictionId())) {
                    out.add(IssueCode.CASE_CONTRADICTION_UNREACHABLE,
                            "contradictions[%s]".formatted(x.contradictionId()),
                            "증언이나 증거를 얻을 수 없어 이 모순은 깰 수 없음");
                }
            }
        }

        /**
         * 누구를 지목해도 대결이 시작되므로, 범인이 아닌 용의자는 지목당했을 때 할 반론이 하나씩 있어야 한다.
         * 범인은 rebuttals로 반론한다.
         */
        void checkDefenses() {
            String culprit = c.truth().culpritNpcId();
            List<Defense> defenses = c.truth().defenses();
            Set<String> defended = new HashSet<>();
            for (int i = 0; i < defenses.size(); i++) {
                String path = "truth.defenses[%d].npcId".formatted(i);
                String npcId = defenses.get(i).npcId();
                if (!suspectIds.contains(npcId)) {
                    out.add(IssueCode.CASE_UNKNOWN_NPC, path, "용의자 목록에 없는 '%s'".formatted(npcId));
                } else if (npcId.equals(culprit)) {
                    out.add(IssueCode.CASE_DEFENSE_MISMATCH, path,
                            "범인 '%s'의 반론은 defenses가 아니라 rebuttals에 씀".formatted(npcId));
                } else if (!defended.add(npcId)) {
                    out.add(IssueCode.CASE_DEFENSE_MISMATCH, path, "'%s'의 반론이 둘 이상".formatted(npcId));
                }
            }
            for (Suspect s : c.suspects()) {
                if (!s.npcId().equals(culprit) && !defended.contains(s.npcId())) {
                    out.add(IssueCode.CASE_DEFENSE_MISMATCH, "truth.defenses",
                            "'%s'를 지목했을 때 할 반론이 없음".formatted(s.npcId()));
                }
            }
        }

        /** 기회/수단/동기 칸마다 실제로 얻을 수 있는 단서가 하나 이상 있어야 한다. */
        void checkRebuttals(CaseSolver solver) {
            List<Rebuttal> rebuttals = c.truth().rebuttals();
            for (int i = 0; i < rebuttals.size(); i++) {
                String path = "truth.rebuttals[%d]".formatted(i);
                boolean any = false;
                for (String id : rebuttals.get(i).evidence()) {
                    if (index.clue(id).isEmpty()) {
                        out.add(IssueCode.CASE_UNKNOWN_CLUE, path + ".evidence", "없는 단서 '%s'".formatted(id));
                    } else {
                        any |= solver.reachable(id);
                    }
                }
                if (!any) {
                    out.add(IssueCode.CASE_REBUTTAL_UNREACHABLE, path,
                            "'%s' 반론을 깰 단서를 얻을 방법이 없음".formatted(rebuttals.get(i).label()));
                }
            }
        }

        /** 경고: 범인에게 깰 모순이 없음, 아무 단서도 주지 않는 인물. */
        void checkPeople(CaseSolver solver) {
            String culprit = c.truth().culpritNpcId();
            boolean culpritBreakable = c.contradictions().stream()
                    .filter(x -> solver.breakableContradictions().contains(x.contradictionId()))
                    .anyMatch(x -> index.speaker(x.statementId()).filter(culprit::equals).isPresent());
            if (suspectIds.contains(culprit) && !culpritBreakable) {
                out.add(IssueCode.CASE_CULPRIT_UNBREAKABLE, "contradictions",
                        "범인 '%s'의 증언 중 깰 수 있는 모순이 없음".formatted(culprit));
            }
            Set<String> talkative = new HashSet<>();
            for (Clue clue : c.clues()) {
                SourceType t = clue.source().type();
                if (t == SourceType.TALK || t == SourceType.ANALYSIS) {
                    talkative.add(clue.source().npcId());
                }
            }
            for (Suspect s : c.suspects()) {
                if (!talkative.contains(s.npcId())) {
                    out.add(IssueCode.CASE_NPC_SILENT, "suspects[%s]".formatted(s.npcId()),
                            "이 용의자에게서 얻을 수 있는 증언이 없음");
                }
            }
            for (String inv : investigatorIds) {
                if (!talkative.contains(inv)) {
                    out.add(IssueCode.CASE_NPC_SILENT, "investigators[%s]".formatted(inv),
                            "이 사건에서 이 수사관에게 얻을 수 있는 단서가 없음");
                }
            }
        }
    }
}

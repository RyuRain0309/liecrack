package kr.honestinvestigator.scenario.validation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.Choice;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.model.InvestigationPoint;
import kr.honestinvestigator.scenario.model.Job;
import kr.honestinvestigator.scenario.model.Room;
import kr.honestinvestigator.scenario.model.SourceType;
import kr.honestinvestigator.scenario.model.Suspect;
import kr.honestinvestigator.scenario.model.TimelineEvent;

/** 사건 검증: 맵과의 참조 무결성 + 풀이 가능성(핵심 단서 도달 라운드, 직업 커버리지). */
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
        ClueReachability reach = ClueReachability.compute(c.clues());
        ctx.checkUnlockGraph(reach);
        ctx.checkSolutionPath(reach);
        ctx.checkJobCoverage();
        return out.issues();
    }

    private static final class Context {
        private final CaseFile c;
        private final GameMap map;
        private final IssueCollector out;

        private final Set<String> roomIds = new HashSet<>();
        private final Map<String, InvestigationPoint> points = new HashMap<>();
        private final Set<String> jobIds = new HashSet<>();
        private final Map<String, Clue> clues = new HashMap<>();
        private final Set<String> npcIds;
        private final Set<String> motiveIds;
        private final Set<String> methodIds;

        Context(CaseFile c, GameMap map, IssueCollector out) {
            this.c = c;
            this.map = map;
            this.out = out;
            for (Room room : map.rooms()) {
                roomIds.add(room.roomId());
                room.investigationPoints().forEach(p -> points.putIfAbsent(p.pointId(), p));
            }
            map.jobs().forEach(j -> jobIds.add(j.jobId()));
            c.clues().forEach(clue -> clues.putIfAbsent(clue.clueId(), clue));

            out.uniqueIds(c.clues(), Clue::clueId, IssueCode.CASE_DUPLICATE_ID, "clues");
            npcIds = out.uniqueIds(c.suspects(), Suspect::npcId, IssueCode.CASE_DUPLICATE_ID, "suspects");
            motiveIds = out.uniqueIds(c.motiveOptions(), Choice::id, IssueCode.CASE_DUPLICATE_ID, "motiveOptions");
            methodIds = out.uniqueIds(c.methodOptions(), Choice::id, IssueCode.CASE_DUPLICATE_ID, "methodOptions");
        }

        /** 피해자, 용의자, 진실(범인/동기/수법/타임라인), 선택지. */
        void checkSetup() {
            if (!points.containsKey(c.victim().foundAtPointId())) {
                out.add(IssueCode.CASE_UNKNOWN_POINT, "victim.foundAtPointId",
                        "맵에 없는 조사 포인트 '%s'".formatted(c.victim().foundAtPointId()));
            }
            for (Suspect s : c.suspects()) {
                if (!roomIds.contains(s.roomId())) {
                    out.add(IssueCode.CASE_UNKNOWN_ROOM, "suspects[%s].roomId".formatted(s.npcId()),
                            "맵에 없는 방 '%s'".formatted(s.roomId()));
                }
                checkAnswers(s);
            }
            if (!npcIds.contains(c.truth().culpritNpcId())) {
                out.add(IssueCode.CASE_UNKNOWN_NPC, "truth.culpritNpcId",
                        "범인 '%s'가 용의자 목록에 없음".formatted(c.truth().culpritNpcId()));
            }
            checkOptions("motiveOptions", c.motiveOptions(), motiveIds, "truth.motiveId", c.truth().motiveId());
            checkOptions("methodOptions", c.methodOptions(), methodIds, "truth.methodId", c.truth().methodId());

            List<TimelineEvent> timeline = c.truth().timeline();
            for (int i = 0; i < timeline.size(); i++) {
                TimelineEvent e = timeline.get(i);
                if (e.npcId() != null && !npcIds.contains(e.npcId())) {
                    out.add(IssueCode.CASE_UNKNOWN_NPC, "truth.timeline[%d].npcId".formatted(i),
                            "용의자 목록에 없는 NPC '%s'".formatted(e.npcId()));
                }
                if (e.roomId() != null && !roomIds.contains(e.roomId())) {
                    out.add(IssueCode.CASE_UNKNOWN_ROOM, "truth.timeline[%d].roomId".formatted(i),
                            "맵에 없는 방 '%s'".formatted(e.roomId()));
                }
            }
        }

        /** 직업별 답변: 맵에 없는 직업이면 오류, 빠진 직업이 있으면 경고. */
        private void checkAnswers(Suspect s) {
            String path = "suspects[%s].answers".formatted(s.npcId());
            for (String job : s.answers().keySet()) {
                if (!jobIds.contains(job)) {
                    out.add(IssueCode.CASE_UNKNOWN_JOB, path, "맵에 없는 직업 '%s'".formatted(job));
                }
            }
            for (Job job : map.jobs()) {
                if (!s.answers().containsKey(job.jobId())) {
                    out.add(IssueCode.CASE_NPC_NO_ANSWER, path,
                            "%s의 질문(%s)에 대한 답변이 없음".formatted(job.name(), job.jobId()));
                }
            }
        }

        private void checkOptions(String listPath, List<Choice> options, Set<String> ids,
                                  String answerPath, String answer) {
            if (options.size() < GameRules.MIN_CHOICE_OPTIONS) {
                out.add(IssueCode.CASE_TOO_FEW_OPTIONS, listPath,
                        "선택지는 최소 %d개 필요(현재 %d개)".formatted(GameRules.MIN_CHOICE_OPTIONS, options.size()));
            }
            if (!ids.contains(answer)) {
                out.add(IssueCode.CASE_UNKNOWN_OPTION, answerPath, "정답 '%s'가 선택지에 없음".formatted(answer));
            }
        }

        /** 단서 출처, 공개 직업, 가리키는 NPC, 해금 조건. */
        void checkClues() {
            int rounds = c.meta().rounds();
            for (Clue clue : c.clues()) {
                String path = "clues[%s]".formatted(clue.clueId());
                InvestigationPoint point = checkSource(clue, path);

                for (String job : clue.revealedTo()) {
                    if (!jobIds.contains(job)) {
                        out.add(IssueCode.CASE_UNKNOWN_JOB, path + ".revealedTo", "맵에 없는 직업 '%s'".formatted(job));
                    } else if (point != null && !point.jobs().contains(job)) {
                        out.add(IssueCode.CASE_JOB_CANNOT_INVESTIGATE_POINT, path + ".revealedTo",
                                "직업 '%s'는 포인트 '%s'를 조사할 수 없음(맵 point.jobs: %s)"
                                        .formatted(job, point.pointId(), point.jobs()));
                    }
                }
                if (clue.pointsTo() != null && !npcIds.contains(clue.pointsTo())) {
                    out.add(IssueCode.CASE_UNKNOWN_NPC, path + ".pointsTo",
                            "용의자 목록에 없는 NPC '%s'".formatted(clue.pointsTo()));
                }
                for (String req : clue.requires()) {
                    if (!clues.containsKey(req)) {
                        out.add(IssueCode.CASE_UNKNOWN_CLUE, path + ".unlock.requires", "없는 단서 '%s'".formatted(req));
                    }
                }
                if (clue.fromRound() > rounds) {
                    out.add(IssueCode.CASE_FROM_ROUND_OUT_OF_RANGE, path + ".unlock.fromRound",
                            "fromRound %d > 사건 라운드 수 %d".formatted(clue.fromRound(), rounds));
                }
            }
        }

        /** 출처가 실재하는지 확인하고, POINT 출처면 해당 포인트를 돌려준다. */
        private InvestigationPoint checkSource(Clue clue, String path) {
            if (clue.source().type() == SourceType.POINT) {
                InvestigationPoint point = points.get(clue.source().pointId());
                if (point == null) {
                    out.add(IssueCode.CASE_UNKNOWN_POINT, path + ".source.pointId",
                            "맵에 없는 조사 포인트 '%s'".formatted(clue.source().pointId()));
                }
                return point;
            }
            if (!npcIds.contains(clue.source().npcId())) {
                out.add(IssueCode.CASE_UNKNOWN_NPC, path + ".source.npcId",
                        "용의자 목록에 없는 NPC '%s'".formatted(clue.source().npcId()));
            }
            return null;
        }

        void checkUnlockGraph(ClueReachability reach) {
            for (String id : reach.cyclicClues()) {
                out.add(IssueCode.CASE_UNLOCK_CYCLE, "clues[%s].unlock.requires".formatted(id),
                        "선행 단서가 순환함");
            }
            for (Clue clue : clues.values()) {
                boolean directProblem = reach.cyclicClues().contains(clue.clueId())
                        || clue.requires().stream().anyMatch(r -> !clues.containsKey(r));
                if (!directProblem && reach.earliestRound(clue.clueId()).isEmpty()) {
                    out.add(IssueCode.CASE_CLUE_UNREACHABLE, "clues[%s]".formatted(clue.clueId()),
                            "선행 단서를 얻을 수 없어 이 단서도 얻을 수 없음");
                }
            }
        }

        void checkSolutionPath(ClueReachability reach) {
            String culprit = c.truth().culpritNpcId();
            int rounds = c.meta().rounds();
            Set<String> seen = new LinkedHashSet<>();
            boolean pointsToCulprit = false;

            for (String id : c.solutionPath()) {
                String path = "solutionPath[%s]".formatted(id);
                if (!seen.add(id)) {
                    out.add(IssueCode.CASE_SOLUTION_DUPLICATE, path, "중복된 단서");
                    continue;
                }
                Clue clue = clues.get(id);
                if (clue == null) {
                    out.add(IssueCode.CASE_UNKNOWN_CLUE, path, "없는 단서 '%s'".formatted(id));
                    continue;
                }
                if (clue.isRedHerring()) {
                    out.add(IssueCode.CASE_SOLUTION_RED_HERRING, path, "레드헤링은 풀이 경로에 넣을 수 없음");
                }
                long jobs = clue.revealedTo().stream().filter(jobIds::contains).distinct().count();
                if (jobs < GameRules.MIN_JOBS_PER_SOLUTION_CLUE) {
                    out.add(IssueCode.CASE_SOLUTION_TOO_FEW_JOBS, path,
                            "핵심 단서는 최소 %d개 직업에게 공개되어야 함(현재 %d)"
                                    .formatted(GameRules.MIN_JOBS_PER_SOLUTION_CLUE, jobs));
                }
                if (culprit.equals(clue.pointsTo())) {
                    pointsToCulprit = true;
                } else if (clue.pointsTo() != null) {
                    out.add(IssueCode.CASE_SOLUTION_POINTS_ELSEWHERE, path,
                            "범인이 아닌 '%s'를 가리킴".formatted(clue.pointsTo()));
                }
                OptionalInt earliest = reach.earliestRound(id);
                if (earliest.isPresent() && earliest.getAsInt() > rounds) {
                    out.add(IssueCode.CASE_SOLUTION_TOO_LATE, path,
                            "최소 %d라운드에야 얻을 수 있는데 사건은 %d라운드".formatted(earliest.getAsInt(), rounds));
                }
            }
            if (!pointsToCulprit) {
                out.add(IssueCode.CASE_SOLUTION_NOT_POINTING_CULPRIT, "solutionPath",
                        "범인 '%s'를 가리키는(pointsTo) 단서가 없음".formatted(culprit));
            }
        }

        void checkJobCoverage() {
            Set<String> solution = new HashSet<>(c.solutionPath());
            for (Job job : map.jobs()) {
                boolean any = false;
                boolean anySolution = false;
                boolean canLie = false;
                for (Clue clue : c.clues()) {
                    if (clue.revealedTo().contains(job.jobId())) {
                        any = true;
                        anySolution |= solution.contains(clue.clueId());
                        canLie |= clue.hasFalseVersion();
                    }
                }
                if (any && !canLie) {
                    out.add(IssueCode.CASE_JOB_CANNOT_LIE, "clues",
                            "직업 '%s'가 볼 수 있는 단서 중 거짓 버전(falseText)이 있는 것이 없음".formatted(job.jobId()));
                }
                if (!any) {
                    out.add(IssueCode.CASE_JOB_WITHOUT_CLUE, "clues",
                            "직업 '%s'가 받을 수 있는 단서가 없음".formatted(job.jobId()));
                } else if (!anySolution) {
                    out.add(IssueCode.CASE_JOB_WITHOUT_SOLUTION_CLUE, "solutionPath",
                            "직업 '%s'는 핵심 단서를 하나도 볼 수 없음".formatted(job.jobId()));
                }
            }
        }
    }
}

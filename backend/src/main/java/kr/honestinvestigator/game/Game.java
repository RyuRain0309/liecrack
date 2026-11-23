package kr.honestinvestigator.game;

import static kr.honestinvestigator.game.Josa.eulReul;
import static kr.honestinvestigator.game.Josa.eunNeun;
import static kr.honestinvestigator.game.Josa.euro;
import static kr.honestinvestigator.game.Josa.gwaWa;
import static kr.honestinvestigator.game.Josa.iGa;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.Choice;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.ClueSource;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.model.Interview;
import kr.honestinvestigator.scenario.model.InvestigationPoint;
import kr.honestinvestigator.scenario.model.Job;
import kr.honestinvestigator.scenario.model.Room;
import kr.honestinvestigator.scenario.model.SourceType;
import kr.honestinvestigator.scenario.model.Suspect;

/**
 * 한 판의 게임 상태와 규칙 (2단계: 1인 핫시트).
 *
 * <ul>
 *   <li>INVESTIGATE: 직업이 맵 순서대로 차례를 갖는다. 이동은 자유, 조사·대화는 AP를 하나씩 쓴다.</li>
 *   <li>REPORT: 직업마다 공유할 단서를 고른다. 모두 제출하면 동시에 공개되고, 공개된 단서는 모두가 "아는" 단서가 된다.</li>
 *   <li>단서 해금: 직업이 볼 수 있고, fromRound가 지났고, requires를 모두 알면(본인 발견 또는 공개) 얻을 수 있다.</li>
 *   <li>라운드마다 모든 직업은 시작 방에서 AP를 가득 채워 출발한다.</li>
 * </ul>
 * 모든 공개 메서드는 synchronized. 상태를 읽어 화면을 만들 때도 이 객체로 동기화한다.
 */
public final class Game {

    private final String gameId;
    private final CaseFile caseFile;
    private final GameMap map;
    private final int apPerRound;

    private final Map<String, Room> rooms = new LinkedHashMap<>();
    private final Map<String, InvestigationPoint> points = new HashMap<>();
    private final Map<String, String> roomOfPoint = new HashMap<>();
    private final Map<String, Suspect> suspects = new LinkedHashMap<>();
    private final Map<String, Job> jobs = new LinkedHashMap<>();
    private final Map<String, JobState> jobStates = new LinkedHashMap<>();
    private final List<String> turnOrder;

    private final List<Report> reports = new ArrayList<>();
    private final Set<String> publicClueIds = new LinkedHashSet<>();
    private final Map<String, List<String>> pendingReports = new LinkedHashMap<>();
    private final List<LogEntry> log = new ArrayList<>();

    private GamePhase phase = GamePhase.CASE_INTRO;
    private int round = 0;
    private int turnIndex = 0;
    private AccusationResult result;

    public Game(String gameId, CaseFile caseFile, GameMap map, int apPerRound) {
        if (!caseFile.mapId().equals(map.mapId())) {
            throw new IllegalArgumentException("사건 %s는 맵 %s용이 아님".formatted(caseFile.caseId(), map.mapId()));
        }
        this.gameId = gameId;
        this.caseFile = caseFile;
        this.map = map;
        this.apPerRound = apPerRound;
        for (Room room : map.rooms()) {
            rooms.put(room.roomId(), room);
            for (InvestigationPoint p : room.investigationPoints()) {
                points.put(p.pointId(), p);
                roomOfPoint.put(p.pointId(), room.roomId());
            }
        }
        caseFile.suspects().forEach(s -> suspects.put(s.npcId(), s));
        map.jobs().forEach(j -> {
            jobs.put(j.jobId(), j);
            jobStates.put(j.jobId(), new JobState(j.jobId(), map.startRoomId()));
        });
        this.turnOrder = List.copyOf(jobs.keySet());
    }

    // ------------------------------------------------------------------ 페이즈 진행

    public synchronized void start() {
        requirePhase(GamePhase.CASE_INTRO);
        startRound(1);
    }

    public synchronized void endTurn() {
        requirePhase(GamePhase.INVESTIGATE);
        turnIndex++;
        if (turnIndex == turnOrder.size()) {
            transition(GamePhase.REPORT);
            turnIndex = 0;
            pendingReports.clear();
            log.add(new LogEntry(round, null, "라운드 %d 조사 종료. 직업마다 공유할 단서를 고른다.".formatted(round)));
        }
    }

    /** 현재 리포트 차례인 직업이 공유할 단서를 제출한다. 모두 제출하면 동시에 공개된다. */
    public synchronized void submitReport(List<String> clueIds) {
        requirePhase(GamePhase.REPORT);
        String jobId = activeJobId();
        Set<String> candidates = new LinkedHashSet<>(reportCandidates(jobId));
        List<String> chosen = clueIds == null ? List.of() : List.copyOf(new LinkedHashSet<>(clueIds));
        for (String id : chosen) {
            if (!candidates.contains(id)) {
                throw new GameRuleException(RuleViolation.CLUE_NOT_REPORTABLE,
                        "공유할 수 없는 단서: " + id + " (본인이 찾았고 아직 공개되지 않은 단서만 공유 가능)");
            }
        }
        pendingReports.put(jobId, chosen);
        turnIndex++;
        if (turnIndex == turnOrder.size()) {
            revealReports();
        }
    }

    private void revealReports() {
        int shared = 0;
        for (var entry : pendingReports.entrySet()) {
            reports.add(new Report(round, entry.getKey(), entry.getValue()));
            for (String id : entry.getValue()) {
                if (publicClueIds.add(id)) {
                    shared++;
                }
            }
        }
        pendingReports.clear();
        log.add(new LogEntry(round, null, "라운드 %d 리포트 공개: 단서 %d개가 공유됐다.".formatted(round, shared)));
        if (round < caseFile.meta().rounds()) {
            startRound(round + 1);
        } else {
            transition(GamePhase.FINAL_VOTE);
            turnIndex = 0;
            log.add(new LogEntry(round, null, "모든 라운드가 끝났다. 범인과 동기, 수법을 지목한다."));
        }
    }

    private void startRound(int next) {
        transition(GamePhase.INVESTIGATE);
        round = next;
        turnIndex = 0;
        for (JobState js : jobStates.values()) {
            js.roomId = map.startRoomId();
            js.ap = apPerRound;
        }
        log.add(new LogEntry(round, null, "라운드 %d/%d 시작. 모두 %s에서 출발한다."
                .formatted(round, caseFile.meta().rounds(), rooms.get(map.startRoomId()).name())));
    }

    public synchronized AccusationResult accuse(String culpritNpcId, String motiveId, String methodId) {
        requirePhase(GamePhase.FINAL_VOTE);
        if (!suspects.containsKey(culpritNpcId)) {
            throw new GameRuleException(RuleViolation.UNKNOWN_NPC, "용의자가 아님: " + culpritNpcId);
        }
        requireOption(caseFile.motiveOptions(), motiveId, "동기");
        requireOption(caseFile.methodOptions(), methodId, "수법");
        var truth = caseFile.truth();
        result = new AccusationResult(culpritNpcId, motiveId, methodId,
                truth.culpritNpcId().equals(culpritNpcId),
                truth.motiveId().equals(motiveId),
                truth.methodId().equals(methodId));
        transition(GamePhase.REVEAL);
        log.add(new LogEntry(round, null, "%s 지목했다.".formatted(eulReul(suspects.get(culpritNpcId).name()))));
        return result;
    }

    private static void requireOption(List<Choice> options, String id, String label) {
        if (options.stream().noneMatch(o -> o.id().equals(id))) {
            throw new GameRuleException(RuleViolation.UNKNOWN_OPTION, "없는 %s 선택지: %s".formatted(label, id));
        }
    }

    // ------------------------------------------------------------------ 조사 행동 (현재 차례 직업)

    /**
     * 어느 방이든 행동 포인트 없이 이동한다. 실제로 지나간 경로(인접 방 최단 경로)를 본인 기록에 남긴다.
     * 같은 방이면 아무 일도 일어나지 않는다.
     */
    public synchronized ActionResult move(String roomId) {
        JobState js = actingJob();
        Room target = rooms.get(roomId);
        if (target == null) {
            throw new GameRuleException(RuleViolation.UNKNOWN_ROOM, "없는 방: " + roomId);
        }
        if (roomId.equals(js.roomId)) {
            return new ActionResult("이미 %s에 있다.".formatted(target.name()), List.of());
        }
        List<String> path = shortestPath(js.roomId, roomId);
        js.roomId = roomId;
        StringBuilder route = new StringBuilder();
        for (String id : path.subList(0, path.size() - 1)) {
            route.append(rooms.get(id).name()).append(" → ");
        }
        route.append(euro(target.name())).append(" 이동했다.");
        return record(js, route.toString(), List.of());
    }

    /** 인접 그래프에서 from → to 최단 경로(양 끝 포함). 맵 검증기가 모든 방이 이어져 있음을 보장한다. */
    private List<String> shortestPath(String from, String to) {
        Map<String, String> prev = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>(List.of(from));
        prev.put(from, from);
        while (!queue.isEmpty()) {
            String cur = queue.poll();
            if (cur.equals(to)) {
                break;
            }
            for (String next : rooms.get(cur).adjacent()) {
                if (rooms.containsKey(next) && prev.putIfAbsent(next, cur) == null) {
                    queue.add(next);
                }
            }
        }
        if (!prev.containsKey(to)) {
            throw new IllegalStateException("맵에서 %s → %s 경로가 없음".formatted(from, to));
        }
        List<String> path = new ArrayList<>();
        for (String at = to; !at.equals(from); at = prev.get(at)) {
            path.add(at);
        }
        path.add(from);
        Collections.reverse(path);
        return path;
    }

    public synchronized ActionResult investigate(String pointId) {
        JobState js = actingJob();
        InvestigationPoint point = points.get(pointId);
        if (point == null) {
            throw new GameRuleException(RuleViolation.UNKNOWN_POINT, "없는 조사 포인트: " + pointId);
        }
        if (!roomOfPoint.get(pointId).equals(js.roomId)) {
            throw new GameRuleException(RuleViolation.POINT_NOT_HERE, eunNeun(point.name()) + " 이 방에 없다");
        }
        if (!point.jobs().contains(js.jobId)) {
            throw new GameRuleException(RuleViolation.POINT_NOT_FOR_JOB,
                    "%s 조사할 수 없는 곳이다".formatted(iGa(jobs.get(js.jobId).name())));
        }
        spendAp(js);
        boolean firstVisit = js.visitedPoints.add(pointId);
        List<Clue> found = collect(js, src -> src.type() == SourceType.POINT && pointId.equals(src.pointId()));
        String head = "%s 조사했다.".formatted(eulReul(point.name()));
        if (found.isEmpty()) {
            String tail = firstVisit ? point.description() + " 눈에 띄는 단서는 없다." : "새로 알아낸 것은 없다.";
            return record(js, head + " " + tail, List.of());
        }
        return record(js, head + bullets(found), ids(found));
    }

    /**
     * 같은 방의 인물에게 그 직업의 질문을 한다(AP 1).
     * 새로 얻을 단서가 있으면 단서를, 없으면 그 직업에 대한 인물의 답변을 듣는다.
     * 답변을 이미 들었으면 같은 대답을 되풀이하고, 답변 데이터가 없으면 알리바이를 되풀이한다.
     */
    public synchronized ActionResult talk(String npcId) {
        JobState js = actingJob();
        Suspect npc = suspects.get(npcId);
        if (npc == null) {
            throw new GameRuleException(RuleViolation.UNKNOWN_NPC, "없는 인물: " + npcId);
        }
        if (!npc.roomId().equals(js.roomId)) {
            throw new GameRuleException(RuleViolation.NPC_NOT_HERE, eunNeun(npc.name()) + " 이 방에 없다");
        }
        spendAp(js);
        js.talkedNpcs.add(npcId);
        Interview interview = jobs.get(js.jobId).interview();
        String asked = interview == null
                ? "%s 이야기했다.".formatted(gwaWa(npc.name()))
                : "%s에게 물었다: \"%s\"".formatted(npc.name(), interview.question());

        List<Clue> found = collect(js, src -> src.type() == SourceType.NPC && npcId.equals(src.npcId()));
        if (!found.isEmpty()) {
            return record(js, asked + bullets(found), ids(found));
        }
        String answer = npc.answers().getOrDefault(js.jobId, npc.alibi());
        String reply = js.heardAnswers.add(npcId)
                ? "%s: \"%s\"".formatted(npc.name(), answer)
                : "%s 같은 대답을 되풀이한다: \"%s\"".formatted(eunNeun(npc.name()), answer);
        return record(js, asked + "\n" + reply, List.of());
    }

    private JobState actingJob() {
        requirePhase(GamePhase.INVESTIGATE);
        return jobStates.get(activeJobId());
    }

    private void spendAp(JobState js) {
        if (js.ap <= 0) {
            throw new GameRuleException(RuleViolation.NO_AP, "이번 라운드의 행동 포인트를 모두 썼다");
        }
        js.ap--;
    }

    /** source 조건에 맞고 지금 얻을 수 있는 단서를 모두 얻는다. 얻은 단서로 같은 곳의 단서가 더 열리면 그것도 얻는다. */
    private List<Clue> collect(JobState js, Predicate<ClueSource> atSource) {
        List<Clue> got = new ArrayList<>();
        boolean progress = true;
        while (progress) {
            progress = false;
            for (Clue c : caseFile.clues()) {
                if (atSource.test(c.source()) && obtainable(c, js)) {
                    js.found.put(c.clueId(), round);
                    got.add(c);
                    progress = true;
                }
            }
        }
        return got;
    }

    private boolean obtainable(Clue c, JobState js) {
        return c.revealedTo().contains(js.jobId)
                && round >= c.fromRound()
                && !js.found.containsKey(c.clueId())
                && c.requires().stream().allMatch(r -> js.found.containsKey(r) || publicClueIds.contains(r));
    }

    private ActionResult record(JobState js, String text, List<String> newClueIds) {
        log.add(new LogEntry(round, js.jobId, text));
        return new ActionResult(text, newClueIds);
    }

    private static String bullets(List<Clue> clues) {
        StringBuilder sb = new StringBuilder();
        clues.forEach(c -> sb.append("\n· ").append(c.text()));
        return sb.toString();
    }

    private static List<String> ids(List<Clue> clues) {
        return clues.stream().map(Clue::clueId).toList();
    }

    private void requirePhase(GamePhase expected) {
        if (phase != expected) {
            throw new GameRuleException(RuleViolation.WRONG_PHASE,
                    "지금은 %s 단계가 아니다 (현재 %s)".formatted(expected, phase));
        }
    }

    private void transition(GamePhase next) {
        if (!phase.canTransitionTo(next)) {
            throw new IllegalStateException("허용되지 않은 전이: " + phase + " → " + next);
        }
        phase = next;
    }

    // ------------------------------------------------------------------ 조회

    public String gameId() {
        return gameId;
    }

    public CaseFile caseFile() {
        return caseFile;
    }

    public GameMap map() {
        return map;
    }

    public synchronized GamePhase phase() {
        return phase;
    }

    public synchronized int round() {
        return round;
    }

    public int apPerRound() {
        return apPerRound;
    }

    public List<String> turnOrder() {
        return turnOrder;
    }

    /** 지금 행동(조사 또는 리포트)할 차례인 직업. 그 외 페이즈에서는 null. */
    public synchronized String activeJobId() {
        return phase == GamePhase.INVESTIGATE || phase == GamePhase.REPORT ? turnOrder.get(turnIndex) : null;
    }

    public synchronized int turnIndex() {
        return turnIndex;
    }

    public synchronized String roomOf(String jobId) {
        return jobStates.get(jobId).roomId;
    }

    public synchronized int apOf(String jobId) {
        return jobStates.get(jobId).ap;
    }

    /** 직업이 직접 찾은 단서 (id → 찾은 라운드), 찾은 순서. */
    public synchronized Map<String, Integer> foundBy(String jobId) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(jobStates.get(jobId).found));
    }

    /** 리포트로 공개된 단서 id, 공개된 순서. */
    public synchronized Set<String> publicClueIds() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(publicClueIds));
    }

    /** 직업이 아는 단서 = 직접 찾은 것 + 공개된 것. */
    public synchronized boolean knows(String jobId, String clueId) {
        return jobStates.get(jobId).found.containsKey(clueId) || publicClueIds.contains(clueId);
    }

    public synchronized List<Report> reports() {
        return List.copyOf(reports);
    }

    /** 이 직업이 리포트로 공유할 수 있는 단서: 직접 찾았고 아직 공개되지 않은 것. */
    public synchronized List<String> reportCandidates(String jobId) {
        return jobStates.get(jobId).found.keySet().stream().filter(id -> !publicClueIds.contains(id)).toList();
    }

    public synchronized PointStatus pointStatus(String jobId, String pointId) {
        JobState js = jobStates.get(jobId);
        if (!js.visitedPoints.contains(pointId)) {
            return PointStatus.NOT_VISITED;
        }
        boolean more = caseFile.clues().stream().anyMatch(c -> c.source().type() == SourceType.POINT
                && pointId.equals(c.source().pointId()) && obtainable(c, js));
        return more ? PointStatus.NEW_LEAD : PointStatus.VISITED;
    }

    public synchronized PointStatus npcStatus(String jobId, String npcId) {
        JobState js = jobStates.get(jobId);
        if (!js.talkedNpcs.contains(npcId)) {
            return PointStatus.NOT_VISITED;
        }
        boolean more = caseFile.clues().stream().anyMatch(c -> c.source().type() == SourceType.NPC
                && npcId.equals(c.source().npcId()) && obtainable(c, js));
        return more ? PointStatus.NEW_LEAD : PointStatus.VISITED;
    }

    /** viewer가 볼 수 있는 로그(공개 + 본인 것). viewer가 null이면 공개 로그만. */
    public synchronized List<LogEntry> logFor(String viewerJobId) {
        return log.stream().filter(e -> e.visibleTo(viewerJobId)).toList();
    }

    public synchronized AccusationResult result() {
        return result;
    }

    // ------------------------------------------------------------------ 직업별 상태

    private static final class JobState {
        final String jobId;
        String roomId;
        int ap;
        final Map<String, Integer> found = new LinkedHashMap<>();
        final Set<String> visitedPoints = new HashSet<>();
        final Set<String> talkedNpcs = new HashSet<>();
        /** 단서가 아닌 일반 답변을 이미 들은 인물 */
        final Set<String> heardAnswers = new HashSet<>();

        JobState(String jobId, String roomId) {
            this.jobId = jobId;
            this.roomId = roomId;
        }
    }
}

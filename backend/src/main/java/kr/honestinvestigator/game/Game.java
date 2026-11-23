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
import java.util.Random;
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
 * 한 판의 게임 상태와 규칙 (혼자 하기: 플레이어 1명 + 봇).
 *
 * <ul>
 *   <li>플레이어는 직업 하나를 맡고, 나머지 직업은 봇이 맡는다. 봇 중 하나는 범인에게 매수된 내부자다.</li>
 *   <li>INVESTIGATE: 라운드가 시작되면 봇이 먼저 조사하고, 이어서 플레이어가 조사한다.
 *       이동은 자유, 조사·대화는 AP를 하나씩 쓴다. 라운드마다 모두 시작 방에서 AP를 채워 출발한다.</li>
 *   <li>REPORT: 플레이어가 공유할 단서를 고르면 봇 리포트와 함께 한꺼번에 공개된다.
 *       정직한 봇은 찾은 단서를 모두 진짜로, 내부자 봇은 라운드당 최대 한 개를 거짓 버전으로 공유한다.</li>
 *   <li>MEETING: 공개된 리포트를 보고 게임당 2번 이의 제기를 할 수 있다. 거짓이면 진실이 공개된다.</li>
 *   <li>단서 해금: 직업이 볼 수 있고, fromRound가 지났고, requires를 모두 알면 얻는다.
 *       안다 = 본인이 찾았거나, 진짜로 공유됐거나, 거짓 공유가 이의 제기로 밝혀짐. 거짓 공유만으로는 열리지 않는다.</li>
 * </ul>
 * 모든 공개 메서드는 synchronized. 상태를 읽어 화면을 만들 때도 이 객체로 동기화한다.
 */
public final class Game {

    public static final int CHALLENGES_PER_GAME = 2;
    /** 내부자 봇이 한 라운드에 거짓으로 공유하는 단서 수의 상한 */
    static final int INSIDER_LIES_PER_ROUND = 1;

    private final String gameId;
    private final CaseFile caseFile;
    private final GameMap map;
    private final int apPerRound;
    private final String playerJobId;
    private final String insiderJobId;
    private final Random rng;

    private final Map<String, Room> rooms = new LinkedHashMap<>();
    private final Map<String, InvestigationPoint> points = new HashMap<>();
    private final Map<String, String> roomOfPoint = new HashMap<>();
    private final Map<String, Suspect> suspects = new LinkedHashMap<>();
    private final Map<String, Job> jobs = new LinkedHashMap<>();
    private final Map<String, Clue> clues = new LinkedHashMap<>();
    private final Map<String, JobState> jobStates = new LinkedHashMap<>();

    private final List<SharedEntry> shared = new ArrayList<>();
    private final List<LogEntry> log = new ArrayList<>();

    private GamePhase phase = GamePhase.CASE_INTRO;
    private int round = 0;
    private int challengesLeft = CHALLENGES_PER_GAME;
    private AccusationResult result;

    /**
     * @param playerJobId  플레이어가 맡은 직업
     * @param insiderJobId 내부자 봇의 직업(플레이어 직업과 달라야 함)
     * @param rng          봇의 선택에 쓰는 난수(테스트에서는 고정 시드)
     */
    public Game(String gameId, CaseFile caseFile, GameMap map, int apPerRound,
                String playerJobId, String insiderJobId, Random rng) {
        if (!caseFile.mapId().equals(map.mapId())) {
            throw new IllegalArgumentException("사건 %s는 맵 %s용이 아님".formatted(caseFile.caseId(), map.mapId()));
        }
        this.gameId = gameId;
        this.caseFile = caseFile;
        this.map = map;
        this.apPerRound = apPerRound;
        this.rng = rng;
        for (Room room : map.rooms()) {
            rooms.put(room.roomId(), room);
            for (InvestigationPoint p : room.investigationPoints()) {
                points.put(p.pointId(), p);
                roomOfPoint.put(p.pointId(), room.roomId());
            }
        }
        caseFile.suspects().forEach(s -> suspects.put(s.npcId(), s));
        caseFile.clues().forEach(c -> clues.putIfAbsent(c.clueId(), c));
        map.jobs().forEach(j -> {
            jobs.put(j.jobId(), j);
            jobStates.put(j.jobId(), new JobState(j.jobId(), map.startRoomId()));
        });
        if (!jobs.containsKey(playerJobId)) {
            throw new GameRuleException(RuleViolation.UNKNOWN_JOB, "이 맵에 없는 직업: " + playerJobId);
        }
        if (!jobs.containsKey(insiderJobId) || insiderJobId.equals(playerJobId)) {
            throw new IllegalArgumentException("내부자는 플레이어가 아닌 직업이어야 함: " + insiderJobId);
        }
        this.playerJobId = playerJobId;
        this.insiderJobId = insiderJobId;
    }

    // ------------------------------------------------------------------ 페이즈 진행

    public synchronized void start() {
        requirePhase(GamePhase.CASE_INTRO);
        startRound(1);
    }

    /** 플레이어가 조사를 마치고 리포트 단계로 간다. */
    public synchronized void endTurn() {
        requirePhase(GamePhase.INVESTIGATE);
        transition(GamePhase.REPORT);
    }

    /** 플레이어가 공유할 단서를 제출한다. 봇 리포트와 함께 한꺼번에 공개되고 회의 단계로 간다. */
    public synchronized void submitReport(List<String> clueIds) {
        requirePhase(GamePhase.REPORT);
        Set<String> candidates = new LinkedHashSet<>(reportCandidates(playerJobId));
        List<String> chosen = clueIds == null ? List.of() : List.copyOf(new LinkedHashSet<>(clueIds));
        for (String id : chosen) {
            if (!candidates.contains(id)) {
                throw new GameRuleException(RuleViolation.CLUE_NOT_REPORTABLE,
                        "공유할 수 없는 단서: " + id + " (직접 찾았고 아직 공개되지 않은 단서만 공유 가능)");
            }
        }
        // 모두 정한 뒤 동시에 공개한다. 공개 순서는 맵의 직업 순서.
        Map<String, BotReport> pending = new LinkedHashMap<>();
        for (String jobId : jobs.keySet()) {
            pending.put(jobId, jobId.equals(playerJobId)
                    ? new BotReport(chosen, List.of())
                    : botReport(jobStates.get(jobId)));
        }
        int count = 0;
        for (var e : pending.entrySet()) {
            for (String id : e.getValue().truthful()) {
                shared.add(new SharedEntry(shared.size() + 1, round, e.getKey(), id, false, ChallengeState.NONE));
                count++;
            }
            for (String id : e.getValue().lies()) {
                shared.add(new SharedEntry(shared.size() + 1, round, e.getKey(), id, true, ChallengeState.NONE));
                count++;
            }
        }
        transition(GamePhase.MEETING);
        log.add(new LogEntry(round, null, "라운드 %d 리포트 공개: 단서 %d개가 공유됐다.".formatted(round, count)));
    }

    /**
     * 회의 중 다른 직업이 공유한 항목 하나에 이의를 제기한다(게임당 2번).
     * 거짓이면 진실이 공개되고 연계 조사가 열린다. 진짜면 사실로 확인된다.
     */
    public synchronized ChallengeResult challenge(int entryId) {
        requirePhase(GamePhase.MEETING);
        if (challengesLeft <= 0) {
            throw new GameRuleException(RuleViolation.NO_CHALLENGES_LEFT, "이의 제기를 모두 썼다");
        }
        SharedEntry entry = shared.stream().filter(e -> e.entryId() == entryId).findFirst()
                .orElseThrow(() -> new GameRuleException(RuleViolation.UNKNOWN_ENTRY, "없는 리포트 항목: " + entryId));
        if (!isChallengeable(entry)) {
            throw new GameRuleException(RuleViolation.NOT_CHALLENGEABLE,
                    "이의를 제기할 수 없는 항목이다(내 리포트이거나 이미 판정됨)");
        }
        challengesLeft--;
        Clue clue = clues.get(entry.clueId());
        String who = jobs.get(entry.jobId()).name();
        String text;
        if (entry.falseVersion()) {
            shared.set(shared.indexOf(entry), entry.withState(ChallengeState.EXPOSED));
            text = "이의 제기: %s 공유한 '%s' 보고는 거짓이었다. 진실: %s"
                    .formatted(iGa(who), sourceLabel(clue), clue.text());
        } else {
            shared.set(shared.indexOf(entry), entry.withState(ChallengeState.CONFIRMED));
            text = "이의 제기: %s 공유한 '%s' 보고는 사실로 확인됐다.".formatted(iGa(who), sourceLabel(clue));
        }
        log.add(new LogEntry(round, null, text));
        return new ChallengeResult(entryId, entry.falseVersion(), text);
    }

    /** 회의를 마치고 다음 라운드(또는 최종 지목)로 간다. */
    public synchronized void proceed() {
        requirePhase(GamePhase.MEETING);
        if (round < caseFile.meta().rounds()) {
            startRound(round + 1);
        } else {
            transition(GamePhase.FINAL_VOTE);
            log.add(new LogEntry(round, null, "모든 라운드가 끝났다. 범인과 동기, 수법, 그리고 내부자를 지목한다."));
        }
    }

    private void startRound(int next) {
        transition(GamePhase.INVESTIGATE);
        round = next;
        for (JobState js : jobStates.values()) {
            js.roomId = map.startRoomId();
            js.ap = apPerRound;
        }
        log.add(new LogEntry(round, null, "라운드 %d/%d 시작. 모두 %s에서 출발한다."
                .formatted(round, caseFile.meta().rounds(), rooms.get(map.startRoomId()).name())));
        for (JobState js : jobStates.values()) {
            if (!js.jobId.equals(playerJobId)) {
                botInvestigate(js);
            }
        }
    }

    public synchronized AccusationResult accuse(String culpritNpcId, String motiveId, String methodId,
                                                String insiderGuess) {
        requirePhase(GamePhase.FINAL_VOTE);
        if (!suspects.containsKey(culpritNpcId)) {
            throw new GameRuleException(RuleViolation.UNKNOWN_NPC, "용의자가 아님: " + culpritNpcId);
        }
        requireOption(caseFile.motiveOptions(), motiveId, "동기");
        requireOption(caseFile.methodOptions(), methodId, "수법");
        if (insiderGuess == null || !jobs.containsKey(insiderGuess) || insiderGuess.equals(playerJobId)) {
            throw new GameRuleException(RuleViolation.UNKNOWN_OPTION, "내부자 후보가 아님: " + insiderGuess);
        }
        var truth = caseFile.truth();
        result = new AccusationResult(culpritNpcId, motiveId, methodId, insiderGuess,
                truth.culpritNpcId().equals(culpritNpcId),
                truth.motiveId().equals(motiveId),
                truth.methodId().equals(methodId),
                insiderJobId.equals(insiderGuess));
        transition(GamePhase.REVEAL);
        log.add(new LogEntry(round, null, "%s 범인으로 지목했다.".formatted(eulReul(suspects.get(culpritNpcId).name()))));
        return result;
    }

    private static void requireOption(List<Choice> options, String id, String label) {
        if (options.stream().noneMatch(o -> o.id().equals(id))) {
            throw new GameRuleException(RuleViolation.UNKNOWN_OPTION, "없는 %s 선택지: %s".formatted(label, id));
        }
    }

    // ------------------------------------------------------------------ 플레이어 행동

    public synchronized ActionResult move(String roomId) {
        return doMove(playerActing(), roomId);
    }

    public synchronized ActionResult investigate(String pointId) {
        return doInvestigate(playerActing(), pointId);
    }

    public synchronized ActionResult talk(String npcId) {
        return doTalk(playerActing(), npcId);
    }

    private JobState playerActing() {
        requirePhase(GamePhase.INVESTIGATE);
        return jobStates.get(playerJobId);
    }

    // ------------------------------------------------------------------ 행동 규칙 (플레이어와 봇 공통)

    /** 어느 방이든 AP 없이 이동한다. 지나간 경로(인접 방 최단 경로)를 본인 기록에 남긴다. */
    private ActionResult doMove(JobState js, String roomId) {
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

    private ActionResult doInvestigate(JobState js, String pointId) {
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
     * 답변을 이미 들었으면 같은 대답을 되풀이하고, 답변 데이터가 없으면 알리바이를 말한다.
     */
    private ActionResult doTalk(JobState js, String npcId) {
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

    private void spendAp(JobState js) {
        if (js.ap <= 0) {
            throw new GameRuleException(RuleViolation.NO_AP, "이번 라운드의 행동을 모두 썼다");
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
        if (!c.revealedTo().contains(js.jobId) || round < c.fromRound() || js.found.containsKey(c.clueId())) {
            return false;
        }
        Set<String> truth = publicTruth();
        return c.requires().stream().allMatch(r -> js.found.containsKey(r) || truth.contains(r));
    }

    /** 모두가 진짜 내용을 아는 단서: 진짜로 공유됐거나 거짓 공유가 밝혀진 것. */
    private Set<String> publicTruth() {
        Set<String> ids = new LinkedHashSet<>();
        for (SharedEntry e : shared) {
            if (e.revealsTruth()) {
                ids.add(e.clueId());
            }
        }
        return ids;
    }

    private ActionResult record(JobState js, String text, List<String> newClueIds) {
        log.add(new LogEntry(round, js.jobId, text));
        return new ActionResult(text, newClueIds);
    }

    private static String bullets(List<Clue> found) {
        StringBuilder sb = new StringBuilder();
        found.forEach(c -> sb.append("\n· ").append(c.text()));
        return sb.toString();
    }

    private static List<String> ids(List<Clue> found) {
        return found.stream().map(Clue::clueId).toList();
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

    // ------------------------------------------------------------------ 봇

    /**
     * 봇의 조사: AP가 남는 동안 (1) 새로 볼 것이 생긴 곳 → (2) 안 가 본 지점 → (3) 아직 안 만난 인물 순으로,
     * 같은 순위 안에서는 무작위로 골라 걸어가서 조사·대화한다. 할 것이 없으면 AP를 남긴다.
     */
    private void botInvestigate(JobState js) {
        while (js.ap > 0) {
            Target t = pickTarget(js);
            if (t == null) {
                return;
            }
            doMove(js, t.roomId());
            if (t.npc()) {
                doTalk(js, t.id());
            } else {
                doInvestigate(js, t.id());
            }
        }
    }

    private record Target(String id, String roomId, boolean npc) {
    }

    private Target pickTarget(JobState js) {
        List<Target> leads = new ArrayList<>();
        List<Target> newPoints = new ArrayList<>();
        List<Target> newPeople = new ArrayList<>();
        for (Room room : map.rooms()) {
            for (InvestigationPoint p : room.investigationPoints()) {
                if (!p.jobs().contains(js.jobId)) {
                    continue;
                }
                PointStatus s = pointStatus(js, p.pointId());
                if (s == PointStatus.NEW_LEAD) {
                    leads.add(new Target(p.pointId(), room.roomId(), false));
                } else if (s == PointStatus.NOT_VISITED) {
                    newPoints.add(new Target(p.pointId(), room.roomId(), false));
                }
            }
        }
        for (Suspect s : caseFile.suspects()) {
            PointStatus st = npcStatus(js, s.npcId());
            if (st == PointStatus.NEW_LEAD) {
                leads.add(new Target(s.npcId(), s.roomId(), true));
            } else if (st == PointStatus.NOT_VISITED) {
                newPeople.add(new Target(s.npcId(), s.roomId(), true));
            }
        }
        for (List<Target> tier : List.of(leads, newPoints, newPeople)) {
            if (!tier.isEmpty()) {
                return tier.get(rng.nextInt(tier.size()));
            }
        }
        return null;
    }

    private record BotReport(List<String> truthful, List<String> lies) {
    }

    /** 봇의 리포트: 정직한 봇은 모두 진짜로, 내부자는 거짓 버전이 있는 단서 중 최대 하나를 거짓으로. */
    private BotReport botReport(JobState js) {
        List<String> candidates = new ArrayList<>(reportCandidates(js.jobId));
        if (!js.jobId.equals(insiderJobId)) {
            return new BotReport(candidates, List.of());
        }
        List<String> pool = new ArrayList<>(candidates.stream().filter(id -> clues.get(id).hasFalseVersion()).toList());
        List<String> lies = new ArrayList<>();
        while (lies.size() < INSIDER_LIES_PER_ROUND && !pool.isEmpty()) {
            lies.add(pool.remove(rng.nextInt(pool.size())));
        }
        candidates.removeAll(lies);
        return new BotReport(candidates, lies);
    }

    // ------------------------------------------------------------------ 공통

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

    private String sourceLabel(Clue clue) {
        if (clue.source().type() == SourceType.NPC) {
            return gwaWa(suspects.get(clue.source().npcId()).name()) + "의 대화";
        }
        String pointId = clue.source().pointId();
        return rooms.get(roomOfPoint.get(pointId)).name() + " · " + points.get(pointId).name();
    }

    private boolean isChallengeable(SharedEntry e) {
        return !e.jobId().equals(playerJobId) && e.state() == ChallengeState.NONE;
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

    public String playerJobId() {
        return playerJobId;
    }

    /** 내부자 직업. 서버 전용: 화면에는 REVEAL에서만 내보낸다. */
    public String insiderJobId() {
        return insiderJobId;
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

    public synchronized int challengesLeft() {
        return challengesLeft;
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

    /** 공개된 리포트 항목, 공개 순서. falseVersion은 서버 전용 정보다. */
    public synchronized List<SharedEntry> sharedEntries() {
        return List.copyOf(shared);
    }

    /** 모두가 진짜 내용을 아는 단서 id. */
    public synchronized Set<String> publicClueIds() {
        return Collections.unmodifiableSet(publicTruth());
    }

    /** 직업이 아는 단서 = 직접 찾은 것 + 진짜 내용이 공개된 것. */
    public synchronized boolean knows(String jobId, String clueId) {
        return jobStates.get(jobId).found.containsKey(clueId) || publicTruth().contains(clueId);
    }

    /** 리포트로 공유할 수 있는 단서: 직접 찾았고, 진짜 내용이 아직 공개되지 않았고, 이 직업이 아직 공유하지 않은 것. */
    public synchronized List<String> reportCandidates(String jobId) {
        Set<String> truth = publicTruth();
        Set<String> sharedByMe = new HashSet<>();
        shared.stream().filter(e -> e.jobId().equals(jobId)).forEach(e -> sharedByMe.add(e.clueId()));
        return jobStates.get(jobId).found.keySet().stream()
                .filter(id -> !truth.contains(id) && !sharedByMe.contains(id))
                .toList();
    }

    public synchronized boolean isChallengeable(int entryId) {
        return phase == GamePhase.MEETING && challengesLeft > 0
                && shared.stream().anyMatch(e -> e.entryId() == entryId && isChallengeable(e));
    }

    public synchronized PointStatus pointStatus(String jobId, String pointId) {
        return pointStatus(jobStates.get(jobId), pointId);
    }

    private PointStatus pointStatus(JobState js, String pointId) {
        if (!js.visitedPoints.contains(pointId)) {
            return PointStatus.NOT_VISITED;
        }
        boolean more = caseFile.clues().stream().anyMatch(c -> c.source().type() == SourceType.POINT
                && pointId.equals(c.source().pointId()) && obtainable(c, js));
        return more ? PointStatus.NEW_LEAD : PointStatus.VISITED;
    }

    public synchronized PointStatus npcStatus(String jobId, String npcId) {
        return npcStatus(jobStates.get(jobId), npcId);
    }

    private PointStatus npcStatus(JobState js, String npcId) {
        if (!js.talkedNpcs.contains(npcId)) {
            return PointStatus.NOT_VISITED;
        }
        boolean more = caseFile.clues().stream().anyMatch(c -> c.source().type() == SourceType.NPC
                && npcId.equals(c.source().npcId()) && obtainable(c, js));
        return more ? PointStatus.NEW_LEAD : PointStatus.VISITED;
    }

    /** viewer가 볼 수 있는 로그(공개 + 본인 것). */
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

package kr.honestinvestigator.game.view;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.honestinvestigator.game.AccusationResult;
import kr.honestinvestigator.game.Game;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.Josa;
import kr.honestinvestigator.game.Report;
import kr.honestinvestigator.game.view.GameView.CaseInfo;
import kr.honestinvestigator.game.view.GameView.JobView;
import kr.honestinvestigator.game.view.GameView.LogView;
import kr.honestinvestigator.game.view.GameView.NoteOrigin;
import kr.honestinvestigator.game.view.GameView.NoteView;
import kr.honestinvestigator.game.view.GameView.NpcView;
import kr.honestinvestigator.game.view.GameView.OptionView;
import kr.honestinvestigator.game.view.GameView.PlanRoom;
import kr.honestinvestigator.game.view.GameView.PlanView;
import kr.honestinvestigator.game.view.GameView.PointView;
import kr.honestinvestigator.game.view.GameView.ReportView;
import kr.honestinvestigator.game.view.GameView.ReportedClue;
import kr.honestinvestigator.game.view.GameView.RevealView;
import kr.honestinvestigator.game.view.GameView.SolutionClueView;
import kr.honestinvestigator.game.view.GameView.SuspectView;
import kr.honestinvestigator.game.view.GameView.TimelineView;
import kr.honestinvestigator.game.view.GameView.TurnView;
import kr.honestinvestigator.game.view.GameView.Verdict;
import kr.honestinvestigator.game.view.GameView.VictimView;
import kr.honestinvestigator.game.view.GameView.VoteOptions;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.Choice;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.model.InvestigationPoint;
import kr.honestinvestigator.scenario.model.Job;
import kr.honestinvestigator.scenario.model.Room;
import kr.honestinvestigator.scenario.model.SourceType;
import kr.honestinvestigator.scenario.model.Suspect;

/**
 * {@link Game} → {@link GameView}. 호출하는 쪽에서 game으로 동기화한 상태에서 부른다.
 */
public final class GameViewMapper {

    public GameView toView(Game game) {
        return new Context(game).build();
    }

    private static final class Context {
        private final Game game;
        private final CaseFile c;
        private final GameMap map;
        private final GamePhase phase;
        private final String active;
        private final Map<String, Room> rooms = new LinkedHashMap<>();
        private final Map<String, InvestigationPoint> points = new HashMap<>();
        private final Map<String, String> roomOfPoint = new HashMap<>();
        private final Map<String, Suspect> suspects = new LinkedHashMap<>();
        private final Map<String, Job> jobs = new LinkedHashMap<>();
        private final Map<String, Clue> clues = new LinkedHashMap<>();

        Context(Game game) {
            this.game = game;
            this.c = game.caseFile();
            this.map = game.map();
            this.phase = game.phase();
            this.active = game.activeJobId();
            for (Room room : map.rooms()) {
                rooms.put(room.roomId(), room);
                for (InvestigationPoint p : room.investigationPoints()) {
                    points.put(p.pointId(), p);
                    roomOfPoint.put(p.pointId(), room.roomId());
                }
            }
            c.suspects().forEach(s -> suspects.put(s.npcId(), s));
            map.jobs().forEach(j -> jobs.put(j.jobId(), j));
            c.clues().forEach(cl -> clues.put(cl.clueId(), cl));
        }

        GameView build() {
            boolean voting = phase == GamePhase.FINAL_VOTE || phase == GamePhase.REVEAL;
            return new GameView(
                    game.gameId(),
                    phase,
                    game.round(),
                    c.meta().rounds(),
                    game.apPerRound(),
                    caseInfo(),
                    turn(),
                    phase == GamePhase.INVESTIGATE ? plan() : null,
                    notebook(),
                    reports(),
                    phase == GamePhase.REPORT ? reportCandidates() : List.of(),
                    log(),
                    voting ? voteOptions() : null,
                    phase == GamePhase.REVEAL ? reveal() : null);
        }

        private CaseInfo caseInfo() {
            var v = c.victim();
            return new CaseInfo(
                    c.caseId(),
                    c.meta().title(),
                    c.intro(),
                    new VictimView(v.name(), v.description(), pointLabel(v.foundAtPointId())),
                    c.suspects().stream()
                            .map(s -> new SuspectView(s.npcId(), s.name(), s.description(), rooms.get(s.roomId()).name()))
                            .toList(),
                    map.jobs().stream().map(j -> new JobView(j.jobId(), j.name(), j.description())).toList(),
                    rooms.get(map.startRoomId()).name());
        }

        private TurnView turn() {
            if (active == null) {
                return null;
            }
            Job job = jobs.get(active);
            var interview = job.interview();
            return new TurnView(active, job.name(), job.description(), game.apOf(active),
                    game.turnIndex() + 1, game.turnOrder().size(),
                    interview == null ? "대화" : interview.label(),
                    interview == null ? null : interview.question());
        }

        private PlanView plan() {
            List<PlanRoom> planRooms = map.rooms().stream().map(this::planRoom).toList();
            return new PlanView(map.cols(), map.rows(), game.roomOf(active), planRooms);
        }

        private PlanRoom planRoom(Room room) {
            var layout = room.layout();
            List<PointView> visiblePoints = room.investigationPoints().stream()
                    .filter(p -> p.jobs().contains(active))
                    .map(p -> new PointView(p.pointId(), p.name(), p.description(), game.pointStatus(active, p.pointId())))
                    .toList();
            List<NpcView> npcs = c.suspects().stream()
                    .filter(s -> s.roomId().equals(room.roomId()))
                    .map(s -> new NpcView(s.npcId(), s.name(), game.npcStatus(active, s.npcId())))
                    .toList();
            return new PlanRoom(room.roomId(), room.name(), room.description(),
                    layout.x(), layout.y(), layout.w(), layout.h(), visiblePoints, npcs);
        }

        /** 차례인 직업이 아는 단서(직접 찾은 것 → 공유받은 것 순). 차례가 없으면 공개된 단서만. */
        private List<NoteView> notebook() {
            Set<String> publicIds = game.publicClueIds();
            Map<String, Integer> publicRound = new HashMap<>();
            Map<String, String> sharer = new HashMap<>();
            for (Report r : game.reports()) {
                for (String id : r.clueIds()) {
                    publicRound.putIfAbsent(id, r.round());
                    sharer.putIfAbsent(id, jobs.get(r.jobId()).name());
                }
            }
            List<NoteView> notes = new ArrayList<>();
            Set<String> added = new HashSet<>();
            if (active != null) {
                game.foundBy(active).forEach((id, round) -> {
                    notes.add(note(id, round, NoteOrigin.MINE, null, publicIds.contains(id)));
                    added.add(id);
                });
            }
            if (phase == GamePhase.CASE_INTRO) {
                return notes;
            }
            for (String id : publicIds) {
                if (added.add(id)) {
                    notes.add(note(id, publicRound.get(id), NoteOrigin.SHARED, sharer.get(id), true));
                }
            }
            return notes;
        }

        private NoteView note(String clueId, int round, NoteOrigin origin, String sharedBy, boolean isPublic) {
            Clue clue = clues.get(clueId);
            return new NoteView(clueId, clue.text(), sourceLabel(clue), round, origin, sharedBy, isPublic);
        }

        private List<ReportView> reports() {
            return game.reports().stream()
                    .map(r -> new ReportView(r.round(), r.jobId(), jobs.get(r.jobId()).name(),
                            r.clueIds().stream().map(this::reported).toList()))
                    .toList();
        }

        private ReportedClue reported(String clueId) {
            Clue clue = clues.get(clueId);
            return new ReportedClue(clueId, clue.text(), sourceLabel(clue));
        }

        private List<NoteView> reportCandidates() {
            Map<String, Integer> found = game.foundBy(active);
            return game.reportCandidates(active).stream()
                    .map(id -> note(id, found.get(id), NoteOrigin.MINE, null, false))
                    .toList();
        }

        private List<LogView> log() {
            return game.logFor(active).stream()
                    .map(e -> new LogView(e.round(), e.text(), e.jobId() != null))
                    .toList();
        }

        private VoteOptions voteOptions() {
            return new VoteOptions(
                    c.suspects().stream().map(s -> new OptionView(s.npcId(), s.name())).toList(),
                    options(c.motiveOptions()),
                    options(c.methodOptions()));
        }

        private static List<OptionView> options(List<Choice> choices) {
            return choices.stream().map(o -> new OptionView(o.id(), o.text())).toList();
        }

        private RevealView reveal() {
            AccusationResult r = game.result();
            var truth = c.truth();
            Map<String, Integer> sharedRound = new HashMap<>();
            game.reports().forEach(rep -> rep.clueIds().forEach(id -> sharedRound.putIfAbsent(id, rep.round())));
            return new RevealView(
                    r.investigatorsWin(),
                    r.bonusCount(),
                    new Verdict(suspects.get(r.culpritNpcId()).name(), suspects.get(truth.culpritNpcId()).name(),
                            r.culpritCorrect()),
                    new Verdict(choiceText(c.motiveOptions(), r.motiveId()), choiceText(c.motiveOptions(), truth.motiveId()),
                            r.motiveCorrect()),
                    new Verdict(choiceText(c.methodOptions(), r.methodId()), choiceText(c.methodOptions(), truth.methodId()),
                            r.methodCorrect()),
                    truth.timeline().stream()
                            .map(e -> new TimelineView(e.time(), e.roomId() == null ? null : rooms.get(e.roomId()).name(),
                                    e.event()))
                            .toList(),
                    c.solutionPath().stream()
                            .map(id -> new SolutionClueView(clues.get(id).text(), sourceLabel(clues.get(id)),
                                    sharedRound.get(id)))
                            .toList());
        }

        private static String choiceText(List<Choice> choices, String id) {
            return choices.stream().filter(o -> o.id().equals(id)).findFirst().map(Choice::text).orElse(id);
        }

        private String sourceLabel(Clue clue) {
            if (clue.source().type() == SourceType.NPC) {
                return Josa.gwaWa(suspects.get(clue.source().npcId()).name()) + "의 대화";
            }
            return pointLabel(clue.source().pointId());
        }

        private String pointLabel(String pointId) {
            return rooms.get(roomOfPoint.get(pointId)).name() + " · " + points.get(pointId).name();
        }
    }
}

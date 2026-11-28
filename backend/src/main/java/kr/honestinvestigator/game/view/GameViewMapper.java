package kr.honestinvestigator.game.view;

import static kr.honestinvestigator.game.Josa.iGa;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import kr.honestinvestigator.game.ConfrontLine;
import kr.honestinvestigator.game.Game;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.Line;
import kr.honestinvestigator.game.Person;
import kr.honestinvestigator.game.Verdict;
import kr.honestinvestigator.game.view.GameView.AccusationView;
import kr.honestinvestigator.game.view.GameView.CaseInfo;
import kr.honestinvestigator.game.view.GameView.ConfrontLineView;
import kr.honestinvestigator.game.view.GameView.LineView;
import kr.honestinvestigator.game.view.GameView.FindingView;
import kr.honestinvestigator.game.view.GameView.MissedLie;
import kr.honestinvestigator.game.view.GameView.NoteView;
import kr.honestinvestigator.game.view.GameView.Option;
import kr.honestinvestigator.game.view.GameView.PersonView;
import kr.honestinvestigator.game.view.GameView.PlanPoint;
import kr.honestinvestigator.game.view.GameView.PlanRoom;
import kr.honestinvestigator.game.view.GameView.PlanView;
import kr.honestinvestigator.game.view.GameView.RebuttalView;
import kr.honestinvestigator.game.view.GameView.ConfrontView;
import kr.honestinvestigator.game.view.GameView.RevealView;
import kr.honestinvestigator.game.view.GameView.TimelineView;
import kr.honestinvestigator.game.view.GameView.SuggestionView;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.CaseIndex;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.ClueSource;
import kr.honestinvestigator.scenario.model.Contradiction;
import kr.honestinvestigator.scenario.model.InvestigationPoint;
import kr.honestinvestigator.scenario.model.Rebuttal;
import kr.honestinvestigator.scenario.model.Room;
import kr.honestinvestigator.scenario.model.SourceType;
import kr.honestinvestigator.scenario.model.Topic;

/** {@link Game} → {@link GameView}. 호출하는 쪽이 게임 잠금을 잡고 부른다. Spring 의존 없음. */
public final class GameViewMapper {

    public GameView toView(Game g, boolean aiEnabled) {
        GamePhase phase = g.phase();
        return new GameView(
                g.gameId(),
                phase,
                caseInfo(g),
                g.credibility(),
                Game.MAX_CREDIBILITY,
                aiEnabled,
                // 범인 지목·대결은 모두를 모은 로비 장면에서 하므로 평면도(맵)도 보낸다. 조사 때 보낸 것과 같다
                phase == GamePhase.INVESTIGATE || phase == GamePhase.ACCUSE || phase == GamePhase.CONFRONT ? plan(g) : null,
                notebook(g),
                people(g),
                finding(g.finding()),
                phase == GamePhase.ACCUSE || phase == GamePhase.CONFRONT || endedInAccusation(g) ? accusation(g) : null,
                g.confrontPaused(),
                g.failed(),
                // 실패한 판은 재도전할 수 있으므로 진상을 보기로 고르기 전에는 보내지 않는다
                phase == GamePhase.REVEAL && !g.failed() ? reveal(g) : null);
    }

    private CaseInfo caseInfo(Game g) {
        CaseFile c = g.caseFile();
        String foundAt = pointLabel(g, c.victim().foundAtPointId());
        return new CaseInfo(c.meta().title(), c.intro(), g.map().name(), g.map().detective().name(),
                g.map().detective().description(), c.victim().name(), c.victim().description(), foundAt,
                c.victim().foundAtPointId(), roomName(g, g.map().startRoomId()));
    }

    private PlanView plan(Game g) {
        List<PlanRoom> rooms = new ArrayList<>();
        for (Room r : g.map().rooms()) {
            List<PlanPoint> points = r.investigationPoints().stream()
                    .map(p -> new PlanPoint(p.pointId(), p.name(), p.description(),
                            g.pointProgress(p.pointId()) != Game.Progress.NOT_YET))
                    .toList();
            List<String> people = g.people().values().stream()
                    .filter(p -> p.roomId().equals(r.roomId()))
                    .map(Person::npcId)
                    .toList();
            var l = r.layout();
            rooms.add(new PlanRoom(r.roomId(), r.name(), r.description(), l.x(), l.y(), l.w(), l.h(), r.adjacent(), points, people));
        }
        return new PlanView(g.map().cols(), g.map().rows(), g.roomId(), rooms);
    }

    private List<NoteView> notebook(Game g) {
        CaseIndex index = g.index();
        List<NoteView> notes = new ArrayList<>();
        for (String id : g.notebook()) {
            Clue c = index.clue(id).orElseThrow();
            String speaker = index.speaker(id).orElse(null);
            boolean statement = c.isTestimony() && speaker != null && g.people().get(speaker).suspect();
            // 단서 그림의 재료: 물증은 찾은 조사 지점, 증언·감정·자백은 그 말을 한 사람
            ClueSource s = c.source();
            String npcId = s.type() == SourceType.BREAK ? speaker : s.npcId();
            notes.add(new NoteView(id, c.kind(), c.title(), c.text(), source(g, c), s.type(), s.pointId(), npcId, speaker,
                    statement, statement && g.isBroken(id), List.copyOf(g.missedEvidence(id)),
                    s.type() == SourceType.ANALYSIS ? s.input() : null, corrects(g, s)));
        }
        return notes;
    }

    /** 자백·털어놓은 말이 고친 원래 증언: 그 모순이 짚은 증언이 깨져 있을 때만(깨지기 전에는 이 단서도 없다) */
    private static String corrects(Game g, ClueSource s) {
        if (s.type() != SourceType.BREAK) return null;
        return g.index().contradiction(s.contradictionId())
                .map(x -> x.statementId())
                .filter(g::isBroken)
                .orElse(null);
    }

    private String source(Game g, Clue c) {
        ClueSource s = c.source();
        return switch (s.type()) {
            case POINT -> pointLabel(g, s.pointId());
            case TALK -> who(g, s.npcId()) + "의 말";
            case ANALYSIS -> who(g, s.npcId()) + "의 감정";
            case BREAK -> g.index().speaker(c.clueId()).map(id -> iGa(who(g, id)) + " 털어놓음").orElse("자백");
        };
    }

    /** 수사관은 이름 뒤에 직책을 붙인다. 예: 문소영(선상 의사) */
    private static String who(Game g, String npcId) {
        Person p = g.people().get(npcId);
        return p.suspect() ? p.name() : "%s(%s)".formatted(p.name(), p.title());
    }

    private List<PersonView> people(Game g) {
        List<PersonView> out = new ArrayList<>();
        for (Person p : g.people().values()) {
            boolean met = g.met(p.npcId());
            List<SuggestionView> suggestions = new ArrayList<>();
            if (!met) {
                suggestions.add(new SuggestionView(Game.INTRO, Game.INTRO_QUESTION));
            }
            for (Topic t : Topic.forPerson(p.suspect())) {
                if (!g.topicSpent(p.npcId(), t)) {
                    suggestions.add(new SuggestionView(t.name(), t.question()));
                }
            }
            if (!p.suspect()) {
                suggestions.add(new SuggestionView(Game.ADVICE, Game.ADVICE_QUESTION));
            }
            List<LineView> lines = g.conversation(p.npcId()).stream().map(GameViewMapper::line).toList();
            out.add(new PersonView(p.npcId(), p.name(), p.title(), p.description(), p.roomId(),
                    roomName(g, p.roomId()), p.suspect(), p.specialty(), g.isCleared(p.npcId()), met, suggestions, lines,
                    List.copyOf(g.missedOn(p.npcId()))));
        }
        return out;
    }

    /**
     * 대결 도중에 끝났는지(자백, 대결에서 신뢰도를 다 잃음). 그러면 결과 화면 앞의 마무리 장면에
     * 대결의 마지막 말(마지막 반론을 깬 대답, 자백, 헛짚은 증거에 받아친 말)이 필요하다. 게임이 끝났으니 숨길 것이 없다.
     */
    private static boolean endedInAccusation(Game g) {
        return g.phase() == GamePhase.REVEAL && g.verdict() != null && g.verdict().accusedNpcId() != null;
    }

    private AccusationView accusation(Game g) {
        List<Option> suspects = g.people().values().stream()
                .filter(Person::suspect)
                .map(p -> new Option(p.npcId(), p.name(), g.isCleared(p.npcId())))
                .toList();
        List<ConfrontLineView> lines = g.confrontLines().stream().map(GameViewMapper::confrontLine).toList();
        ConfrontView confront = null;
        if (g.phase() == GamePhase.CONFRONT || endedInAccusation(g)) {
            // 범인이 아니면 범인의 첫 반론 자리(번호·이름표)에 머물러, 범인과 맞설 때와 같은 모양이 된다
            List<Rebuttal> rebuttals = g.caseFile().truth().rebuttals();
            int i = g.stageIndex();
            Person accused = g.people().get(g.accusedNpcId());
            confront = new ConfrontView(accused.npcId(), accused.name(), rebuttals.get(i).label(), i + 1,
                    rebuttals.size(), g.currentClaim(), List.copyOf(g.missedRebuttalEvidence()));
        }
        return new AccusationView(suspects, lines, confront);
    }

    private RevealView reveal(Game g) {
        CaseFile c = g.caseFile();
        CaseIndex index = g.index();
        Verdict v = g.verdict();
        List<TimelineView> timeline = c.truth().timeline().stream()
                .map(e -> new TimelineView(e.time(), e.npcId(), e.roomId() == null ? null : roomName(g, e.roomId()),
                        e.event()))
                .toList();
        List<RebuttalView> rebuttals = c.truth().rebuttals().stream()
                .map(r -> new RebuttalView(r.label(), r.claim(),
                        r.evidence().stream().map(id -> index.clue(id).orElseThrow().title()).toList()))
                .toList();
        List<MissedLie> missed = new ArrayList<>();
        for (Contradiction x : c.contradictions()) {
            if (!g.brokenContradictions().contains(x.contradictionId())) {
                String speaker = index.speaker(x.statementId()).map(id -> g.people().get(id).name()).orElse("");
                missed.add(new MissedLie(speaker, index.clue(x.statementId()).orElseThrow().title(),
                        x.evidence().stream().map(id -> index.clue(id).orElseThrow().title()).toList()));
            }
        }
        Map<String, Person> people = g.people();
        String accused = v.accusedNpcId() == null ? null : people.get(v.accusedNpcId()).name();
        return new RevealView(v.ending(), v.solved(), g.retries(), c.truth().culpritNpcId(), people.get(c.truth().culpritNpcId()).name(),
                v.accusedNpcId(), accused,
                v.solved() ? c.truth().confession() : null, c.truth().explanation(), timeline, rebuttals, g.brokenContradictions().size(),
                c.contradictions().size(), missed);
    }

    private static String pointLabel(Game g, String pointId) {
        for (Room r : g.map().rooms()) {
            for (InvestigationPoint p : r.investigationPoints()) {
                if (p.pointId().equals(pointId)) {
                    return r.name() + " · " + p.name();
                }
            }
        }
        return pointId;
    }

    private static String roomName(Game g, String roomId) {
        return g.map().rooms().stream().filter(r -> r.roomId().equals(roomId)).findFirst()
                .map(Room::name).orElse(roomId);
    }

    private static LineView line(Line l) {
        return new LineView(l.detective(), l.text(), l.revealed(), l.mark());
    }

    private static ConfrontLineView confrontLine(ConfrontLine l) {
        return new ConfrontLineView(l.npcId(), l.text(), l.mark(), l.claim());
    }

    private static FindingView finding(Game.Finding f) {
        return f == null ? null : new FindingView(f.seq(), f.pointId(), f.text(), f.clueIds());
    }
}

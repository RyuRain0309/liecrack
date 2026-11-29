package kr.honestinvestigator.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import kr.honestinvestigator.ai.VoiceReply;
import kr.honestinvestigator.ai.VoiceRequest;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.CaseIndex;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.ClueSource;
import kr.honestinvestigator.scenario.model.Contradiction;
import kr.honestinvestigator.scenario.model.Defense;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.model.InvestigationPoint;
import kr.honestinvestigator.scenario.model.Investigator;
import kr.honestinvestigator.scenario.model.Rebuttal;
import kr.honestinvestigator.scenario.model.Reply;
import kr.honestinvestigator.scenario.model.Room;
import kr.honestinvestigator.scenario.model.SourceType;
import kr.honestinvestigator.scenario.model.Suspect;
import kr.honestinvestigator.scenario.model.Topic;

/**
 * 탐정 혼자 하는 게임 한 판. Spring 의존 없음.
 *
 * <p>이동·조사·질문·감정은 무제한이고 대가가 없다. 헛짚은 모순 지적과 틀린 입증만 신뢰도를 깎고,
 * 신뢰도가 0이 되면 수사에서 빠진다(실패). 수첩에 있는 단서만 질문·증거·감정에 쓸 수 있다.
 */
public final class Game {

    public static final int MAX_CREDIBILITY = 5;

    /** 채팅의 추천 질문 중 조언 구하기(승무원)의 id. 나머지 추천 질문 id는 주제({@link Topic}) 이름이다. */
    public static final String ADVICE = "ADVICE";

    /** 조언을 구할 때 탐정이 하는 말. */
    public static final String ADVICE_QUESTION = "지금 무엇부터 보는 게 좋을까요?";

    /** 처음 만난 사람에게 누구인지 묻는 추천 질문의 id. 화면은 처음 말을 걸 때 이것을 저절로 보낸다. */
    public static final String INTRO = "INTRO";

    /** 처음 만난 사람에게 탐정이 하는 말. */
    public static final String INTRO_QUESTION = "실례합니다. 이번 일을 조사하고 있습니다. 누구신가요?";

    /** 진척 표시: 아직 안 함 / 했음 / 했는데 지금 다시 하면 새로 나올 것이 있음. */
    public enum Progress {
        NOT_YET,
        DONE,
        NEW_LEAD
    }

    private final String gameId;
    private final CaseFile caseFile;
    private final GameMap map;
    private final CaseIndex index;
    private final Map<String, Room> rooms = new LinkedHashMap<>();
    private final Map<String, InvestigationPoint> points = new LinkedHashMap<>();
    private final Map<String, String> pointRoom = new HashMap<>();
    private final Map<String, Person> people = new LinkedHashMap<>();

    private GamePhase phase = GamePhase.CASE_INTRO;
    private int credibility = MAX_CREDIBILITY;
    private String roomId;
    private final Set<String> notebook = new LinkedHashSet<>();
    private final Set<String> investigated = new HashSet<>();
    private final Map<String, Set<Topic>> asked = new HashMap<>();
    private final Set<String> broken = new LinkedHashSet<>();
    /** 헛짚은 (증언, 증거) 조합. 같은 조합은 다시 받지 않는다. */
    private final Map<String, Set<String>> missed = new HashMap<>();
    /** 사람별로 모순이라며 내밀었다가 헛짚은 증거(채팅의 [모순 지적]) */
    private final Map<String, Set<String>> missedOn = new HashMap<>();
    private final Map<String, List<Line>> conversations = new LinkedHashMap<>();
    /** 가장 최근에 조사 지점을 살핀 결과(조사 결과 창에 보인다)와 지금까지 살핀 횟수 */
    private Finding finding;
    private int findings;
    /**
     * 최후의 반론: 마지막으로 지목한 용의자(지목 전 null), 범인의 지금 반론 번호(범인을 지목한 적이 없으면 -1),
     * 대결에서 오간 말(다른 사람을 다시 지목해도 이어 붙는다), 반론마다 헛짚은 증거(키: {@link #stageKey()})
     */
    private String accusedNpcId;
    /** 지금 지목한 사람과의 대결이 confrontLines의 어디서 시작했는지(AI에 넘길 최근 대화는 여기서부터) */
    private int accusedFrom;
    private int rebuttalIndex = -1;
    private final List<ConfrontLine> confrontLines = new ArrayList<>();
    private final Map<String, Set<String>> rebuttalMissed = new HashMap<>();
    private int presentations;
    private int chatCalls;
    private Verdict verdict;
    /** 실패한 뒤 조사로 돌아가 다시 한 횟수, 실패한 판의 진상을 봤는지(보면 다시 할 수 없다) */
    private int retries;
    private boolean gaveUp;

    public Game(String gameId, CaseFile caseFile, GameMap map) {
        this.gameId = gameId;
        this.caseFile = caseFile;
        this.map = map;
        this.index = new CaseIndex(caseFile);
        for (Room room : map.rooms()) {
            rooms.put(room.roomId(), room);
            for (InvestigationPoint p : room.investigationPoints()) {
                points.put(p.pointId(), p);
                pointRoom.put(p.pointId(), room.roomId());
            }
        }
        for (Suspect s : caseFile.suspects()) {
            people.put(s.npcId(), new Person(s.npcId(), s.name(), "용의자", s.description(), s.roomId(), true,
                    s.persona(), s.deflect(), s.retort(), null));
        }
        for (Investigator i : map.investigators()) {
            people.put(i.npcId(), new Person(i.npcId(), i.name(), i.role(), i.description(), i.roomId(), false,
                    i.persona(), i.deflect(), null, i.specialty()));
        }
        this.roomId = map.startRoomId();
    }

    // ------------------------------------------------------------------ 단계

    public synchronized void start() {
        requirePhase(GamePhase.CASE_INTRO);
        transition(GamePhase.INVESTIGATE);
    }

    /** 범인 지목 화면으로 간다. 대결에서 물러난 적이 있어도 누구를 지목할지 처음부터 다시 고른다. */
    public synchronized void beginAccusation() {
        requirePhase(GamePhase.INVESTIGATE);
        transition(GamePhase.ACCUSE);
    }

    public synchronized void cancelAccusation() {
        requirePhase(GamePhase.ACCUSE);
        transition(GamePhase.INVESTIGATE);
    }

    // ------------------------------------------------------------------ 탐색

    /** 아무 방으로나 걸어간다(무료). */
    public synchronized void move(String target) {
        requirePhase(GamePhase.INVESTIGATE);
        if (!rooms.containsKey(target)) {
            throw new GameRuleException(RuleViolation.UNKNOWN_ROOM, "없는 방: " + target);
        }
        walkTo(target);
    }

    /** 조사 지점을 살핀다. 그 방에 없으면 먼저 걸어간다. @return 새로 얻은 단서 id */
    public synchronized List<String> investigate(String pointId) {
        requirePhase(GamePhase.INVESTIGATE);
        InvestigationPoint p = points.get(pointId);
        if (p == null) {
            throw new GameRuleException(RuleViolation.UNKNOWN_POINT, "없는 조사 지점: " + pointId);
        }
        walkTo(pointRoom.get(pointId));
        boolean first = investigated.add(pointId);
        List<Clue> found = obtainable(c -> c.source().type() == SourceType.POINT
                && pointId.equals(c.source().pointId()));
        reveal(found);
        // 아직 얻을 수 없는 단서는 모호한 문장만 보인다(정보를 더 얻은 뒤 다시 오면 발견한다)
        String hints = index.clues().values().stream()
                .filter(c -> c.source().type() == SourceType.POINT && pointId.equals(c.source().pointId()))
                .filter(c -> c.before() != null && !notebook.contains(c.clueId()))
                .map(Clue::before)
                .collect(Collectors.joining(" "));
        // 시신이 있는 자리는 "○○의 시신"으로 부른다(맵의 지점 이름은 사건과 상관없이 "침대"처럼 붙어 있다)
        String label = pointId.equals(caseFile.victim().foundAtPointId())
                ? caseFile.victim().name() + "의 시신" : p.name();
        StringBuilder text = new StringBuilder(label);
        if (!found.isEmpty()) {
            text.append(first ? " 조사:" : " 다시 조사:");
            for (Clue c : found) {
                if (c.found() != null) {
                    text.append("\n").append(c.found());
                }
                text.append("\n· ").append(c.text());
            }
            if (!hints.isEmpty()) {
                text.append("\n").append(hints);
            }
        } else if (first) {
            text.append(": ").append(p.description()).append(' ')
                    .append(hints.isEmpty() ? "눈에 띄는 것은 없다." : hints);
        } else {
            text.append(": ").append(hints.isEmpty() ? "이미 조사했다. 지금은 더 얻을 정보가 없다." : hints + " 지금은 그 이상 알 수 없다.");
        }
        finding = new Finding(++findings, pointId, text.toString(), ids(found));
        return ids(found);
    }

    // ------------------------------------------------------------------ 대화

    /** 기본 주제로 묻는다. @return 새로 얻은 단서 id */
    public synchronized List<String> ask(String npcId, Topic topic) {
        requirePhase(GamePhase.INVESTIGATE);
        Person who = person(npcId);
        if (topic == null || topic.forSuspects() != who.suspect()) {
            throw new GameRuleException(RuleViolation.WRONG_TOPIC,
                    "%s에게 물을 수 있는 주제가 아니다: %s".formatted(who.name(), topic));
        }
        walkTo(who.roomId());
        talk(npcId).add(Line.detective(topic.question()));
        asked.computeIfAbsent(npcId, k -> EnumSet.noneOf(Topic.class)).add(topic);
        Predicate<Clue> match = c -> c.source().type() == SourceType.TALK && npcId.equals(c.source().npcId())
                && c.source().topic() == topic;
        if (index.clues().values().stream().noneMatch(match)) {
            // 이 주제에는 단서 대답이 없다: 사건 데이터에 정해 둔 대답(본 게 없으면 없다고), 없으면 회피 대사
            talk(npcId).add(Line.npc(index.reply(npcId, topic).map(Reply::text).orElse(who.deflect())));
            return List.of();
        }
        return answer(who, match);
    }

    /** 수첩의 단서를 보여 주며 묻는다. @return 새로 얻은 단서 id */
    public synchronized List<String> askAbout(String npcId, String clueId) {
        requirePhase(GamePhase.INVESTIGATE);
        Person who = person(npcId);
        Clue about = inNotebook(clueId);
        walkTo(who.roomId());
        talk(npcId).add(Line.detective("이것에 대해 아시는 게 있습니까? (%s)".formatted(about.title())));
        return answer(who, c -> c.source().type() == SourceType.TALK && npcId.equals(c.source().npcId())
                && clueId.equals(c.source().about()));
    }

    /** 수사관에게 단서를 감정 의뢰한다. 분야가 아니면 거절할 뿐 벌점은 없다. @return 새로 얻은 단서 id */
    public synchronized List<String> analyze(String npcId, String clueId) {
        requirePhase(GamePhase.INVESTIGATE);
        Person who = person(npcId);
        if (who.suspect()) {
            throw new GameRuleException(RuleViolation.NOT_AN_INVESTIGATOR, who.name() + "에게는 감정을 맡길 수 없다");
        }
        Clue input = inNotebook(clueId);
        walkTo(who.roomId());
        talk(npcId).add(Line.detective("이것 좀 봐 주시겠습니까? (%s)".formatted(input.title())));
        Predicate<Clue> match = c -> c.source().type() == SourceType.ANALYSIS && npcId.equals(c.source().npcId())
                && clueId.equals(c.source().input());
        if (index.clues().values().stream().noneMatch(match)) {
            talk(npcId).add(Line.npc("그건 제가 볼 수 있는 게 아니네요. 제 분야는 %s입니다.".formatted(who.specialty())));
            return List.of();
        }
        return answer(who, match);
    }

    /**
     * 승무원에게 조언을 구한다(무료, 횟수 제한 없음). 지금까지 모은 것을 보고 다음에 볼 방향만 짚는다.
     * 단서 내용이나 정답 조합은 말하지 않고, 사람·장소·승무원 이름까지만 말한다.
     *
     * @return 조언 대사
     */
    public synchronized String advise(String npcId) {
        requirePhase(GamePhase.INVESTIGATE);
        Person who = person(npcId);
        if (who.suspect()) {
            throw new GameRuleException(RuleViolation.NOT_AN_INVESTIGATOR, who.name() + "에게는 조언을 구할 수 없다");
        }
        walkTo(who.roomId());
        talk(npcId).add(Line.detective(ADVICE_QUESTION));
        String hint = hint(who);
        talk(npcId).add(Line.npc(hint));
        return hint;
    }

    /**
     * 조언 순서: 현장 → 깰 수 있는 모순 → 감정 → 다시 볼 곳 → 방금 알게 된 것과 이어지는 곳 → 안 본 곳
     * → 물을 거리 → 단서로 묻기 → 입증 준비. 조언하는 승무원 자신을 가리킬 때는 "저"라고 한다.
     */
    private String hint(Person advisor) {
        String scene = caseFile.victim().foundAtPointId();
        if (!investigated.contains(scene)) {
            return "먼저 현장부터 보시죠. %s의 %s.".formatted(roomName(pointRoom.get(scene)),
                    Josa.josa(points.get(scene).name(), "이요", "요"));
        }
        for (var x : caseFile.contradictions()) {
            if (notebook.contains(x.statementId()) && !broken.contains(x.contradictionId())
                    && x.evidence().stream().anyMatch(notebook::contains)) {
                String name = index.speaker(x.statementId()).map(id -> people.get(id).name()).orElse("누군가");
                return "%s 씨가 한 말 중에, 지금 수첩에 있는 것과 어긋나는 게 있는 것 같아요. 증언을 하나씩 다시 맞춰 보세요."
                        .formatted(name);
            }
        }
        for (Clue c : obtainable(c -> c.source().type() == SourceType.ANALYSIS)) {
            Person expert = people.get(c.source().npcId());
            if (expert.npcId().equals(advisor.npcId())) {
                return "수첩에 저한테 보여 주실 만한 게 있는 것 같아요. 제 분야는 %s."
                        .formatted(Josa.josa(expert.specialty(), "이에요", "예요"));
            }
            return "%s 씨(%s)에게 보여 줄 만한 게 수첩에 있는 것 같아요. 감정 분야를 한번 확인해 보세요."
                    .formatted(expert.name(), expert.title());
        }
        for (String pointId : points.keySet()) {
            if (pointProgress(pointId) == Progress.NEW_LEAD) {
                return "%s 쪽을 다시 둘러보세요. 새로 알게 된 것과 이어지는 게 있을 거예요."
                        .formatted(roomName(pointRoom.get(pointId)));
            }
        }
        for (String pointId : points.keySet()) {
            boolean chained = pointClues(pointId).stream().anyMatch(c -> !c.requires().isEmpty());
            if (!investigated.contains(pointId) && chained) {
                return "방금 알게 된 것과 이어지는 곳이 있어요. %s 쪽을 보시죠.".formatted(roomName(pointRoom.get(pointId)));
            }
        }
        for (String pointId : points.keySet()) {
            if (!investigated.contains(pointId) && !pointClues(pointId).isEmpty()) {
                return "아직 %s 쪽은 제대로 안 보셨죠? 거기부터 둘러보시죠.".formatted(roomName(pointRoom.get(pointId)));
            }
        }
        for (Person p : people.values()) {
            boolean more = Topic.forPerson(p.suspect()).stream().anyMatch(t -> !obtainable(c ->
                    c.source().type() == SourceType.TALK && p.npcId().equals(c.source().npcId())
                            && c.source().topic() == t).isEmpty());
            if (more) {
                return p.npcId().equals(advisor.npcId())
                        ? "저한테도 아직 여쭤보실 게 남았을 거예요."
                        : "%s 씨에게 아직 들을 이야기가 남은 것 같아요.".formatted(p.name());
            }
        }
        for (Clue c : obtainable(c -> c.source().type() == SourceType.TALK && c.source().about() != null)) {
            Person p = people.get(c.source().npcId());
            return p.npcId().equals(advisor.npcId())
                    ? "수첩에 있는 걸 저한테 보여 주시면 떠오르는 게 있을지도 몰라요."
                    : "%s 씨에게 수첩에 있는 걸 보여 주며 물어보세요. 반응이 달라질지도 몰라요.".formatted(p.name());
        }
        boolean ready = caseFile.truth().rebuttals().stream()
                .allMatch(r -> r.evidence().stream().anyMatch(notebook::contains));
        if (ready) {
            return "이 정도면 범인을 지목해 볼 만해요. 반론이 나오면 차근차근 증거로 받아치세요.";
        }
        return "지금으로선 저도 더 짚을 게 없네요. 모은 증언을 하나씩 다시 맞춰 보세요.";
    }

    private List<Clue> pointClues(String pointId) {
        return obtainable(c -> c.source().type() == SourceType.POINT && pointId.equals(c.source().pointId()));
    }

    private String roomName(String roomId) {
        return rooms.get(roomId).name();
    }

    /** 새로 나올 단서가 있으면 말하고, 없으면 했던 말을 되풀이하거나 회피한다. */
    private List<String> answer(Person who, Predicate<Clue> match) {
        List<Line> talk = talk(who.npcId());
        List<Clue> found = obtainable(match);
        if (!found.isEmpty()) {
            reveal(found);
            found.forEach(c -> talk.add(Line.npc(c.text(), List.of(c.clueId()), Line.Mark.NONE)));
            return ids(found);
        }
        List<Clue> said = index.clues().values().stream().filter(match)
                .filter(c -> notebook.contains(c.clueId())).toList();
        if (said.isEmpty()) {
            talk.add(Line.npc(who.deflect()));
        } else {
            said.forEach(c -> talk.add(Line.npc(c.text())));
        }
        return List.of();
    }

    // ------------------------------------------------------------------ 채팅: 대본으로 답이 정해진 말

    /**
     * 채팅 한 차례: 그 인물과의 대화 기록에서 [from, from + lines.size())에 남긴 말(첫 줄은 탐정의 말).
     * AI가 말투를 입힐 때 이 범위가 그대로인지 확인한다.
     */
    public record TalkTurn(String npcId, int from, List<Line> lines, String shown) {

        public TalkTurn {
            lines = List.copyOf(lines);
        }

        public TalkTurn(String npcId, int from, List<Line> lines) {
            this(npcId, from, lines, null);
        }

        int to() {
            return from + lines.size();
        }
    }

    /**
     * 채팅에서 답이 사건 데이터로 정해진 말: 추천 질문(주제 이름 또는 {@link #ADVICE})이나 수첩 단서를 붙인 말.
     * 얻을 단서를 바로 수첩에 기록하고 대본 대사를 남긴다. 단서를 붙이면 용의자에게는 보여 주며 묻기,
     * 승무원에게는 감정 의뢰와 그 단서에 대한 증언을 함께 확인한다.
     * AI가 쓸 수 있으면 {@link #prepareVoice}·{@link #applyVoice}로 대본 대사에 인물의 말투를 입힌다.
     * 대본 대사가 먼저 남아 있으므로 AI가 실패해도 게임은 그대로 이어진다.
     *
     * @param message 단서를 붙여 보낼 때 탐정이 직접 쓴 말(비면 기본 질문). 추천 질문에는 쓰지 않는다
     */
    public synchronized TalkTurn scriptedTalk(String npcId, String suggestion, String clueId, String message) {
        requirePhase(GamePhase.INVESTIGATE);
        Person who = person(npcId);
        int from = talk(npcId).size();
        if (clueId != null) {
            show(who, clueId, message);
        } else if (INTRO.equals(suggestion)) {
            introduce(who);
        } else if (ADVICE.equals(suggestion)) {
            advise(npcId);
        } else if (suggestion != null) {
            ask(npcId, topicOf(suggestion));
        } else {
            throw new GameRuleException(RuleViolation.BAD_MESSAGE, "추천 질문이나 단서를 골라야 한다");
        }
        List<Line> lines = talk(npcId);
        return new TalkTurn(npcId, from, lines.subList(from, lines.size()), clueId);
    }

    /**
     * 처음 만난 사람이 자기를 소개한다: 이름과 공개 프로필(승무원은 감정 분야까지). 단서는 아니다.
     * 대본 대사는 프로필을 그대로 옮긴 것이라 딱딱하고, AI가 있으면 그 인물의 말투로 바뀐다.
     */
    private void introduce(Person who) {
        walkTo(who.roomId());
        List<Line> talk = talk(who.npcId());
        talk.add(Line.detective(INTRO_QUESTION));
        String intro = who.suspect()
                ? "%s입니다. %s".formatted(who.name(), who.description())
                : "%s입니다. %s 제가 봐 드릴 수 있는 건 %s입니다.".formatted(who.name(), who.description(), who.specialty());
        talk.add(Line.npc(intro));
    }

    /** 이 사람과 말을 나눈 적이 있는지(처음 보는 사람인지). */
    public synchronized boolean met(String npcId) {
        return !talk(npcId).isEmpty();
    }

    private static Topic topicOf(String suggestion) {
        try {
            return Topic.valueOf(suggestion);
        } catch (IllegalArgumentException e) {
            throw new GameRuleException(RuleViolation.WRONG_TOPIC, "없는 질문이다: " + suggestion);
        }
    }

    /** 단서를 보여 주며 묻는다. 승무원이면 감정 결과와 그 단서에 대한 증언을, 용의자면 증언만 확인한다. */
    private List<String> show(Person who, String clueId, String message) {
        Clue about = inNotebook(clueId);
        String npcId = who.npcId();
        walkTo(who.roomId());
        String ask = message == null || message.isBlank()
                ? (who.suspect() ? "이것에 대해 아시는 게 있습니까?" : "이것 좀 봐 주시겠습니까?")
                : message.strip();
        talk(npcId).add(Line.detective("%s (%s)".formatted(ask, about.title())));
        Predicate<Clue> told = c -> c.source().type() == SourceType.TALK && npcId.equals(c.source().npcId())
                && clueId.equals(c.source().about());
        if (who.suspect()) {
            return answer(who, told);
        }
        Predicate<Clue> match = told.or(c -> c.source().type() == SourceType.ANALYSIS
                && npcId.equals(c.source().npcId()) && clueId.equals(c.source().input()));
        if (index.clues().values().stream().noneMatch(match)) {
            talk(npcId).add(Line.npc("그건 제가 볼 수 있는 게 아니네요. 제 분야는 %s입니다.".formatted(who.specialty())));
            return List.of();
        }
        boolean locked = obtainable(match).isEmpty() && index.clues().values().stream().filter(match)
                .anyMatch(c -> !notebook.contains(c.clueId()));
        if (locked) {
            // 감정할 거리는 있지만 아직 이어질 단서가 없다: 회피 대신 무엇이 더 필요한지 짚는다
            talk(npcId).add(Line.npc(LOCKED_ANALYSIS));
            return List.of();
        }
        return answer(who, match);
    }

    /** 승무원에게 보여 준 단서를 감정할 수는 있지만 이어질 단서를 아직 못 모았을 때의 말 */
    static final String LOCKED_ANALYSIS =
            "이것만으로는 아직 더 말씀드릴 게 없네요. 이것과 이어지는 이야기를 더 알아 오시면 다시 봐 드릴게요.";

    /**
     * 대본 대사에 AI가 말투를 입힐 재료. 이번 차례가 그대로이고 AI 횟수가 남았을 때만 만든다(아니면 null).
     * 이번에 할 말(대본 대사)과 이미 한 말만 넣는다. 새로 털어놓을 수 있는 말은 넣지 않아 AI가 단서를 더 꺼낼 수 없다.
     */
    public synchronized VoiceRequest prepareVoice(TalkTurn turn, ChatLimits limits) {
        if (phase != GamePhase.INVESTIGATE || chatCalls >= limits.maxCallsPerGame() || !unchanged(turn)) {
            return null;
        }
        List<Line> replies = turn.lines().subList(1, turn.lines().size());
        if (replies.isEmpty()) {
            return null;
        }
        Person who = person(turn.npcId());
        Set<String> now = new HashSet<>();
        replies.forEach(l -> now.addAll(l.revealed()));
        // 자기소개 대본은 인물 소개 글(3인칭, 옷차림 묘사 포함)이라 본인 말로 옮길 때 고를 것을 알려 준다
        String asked = turn.lines().getFirst().text();
        String intro = INTRO_QUESTION.equals(asked)
                ? "자기소개다. 이름과 하는 일을 1인칭으로 말하고, 나이와 옷차림이나 겉모습 묘사는 뺀다"
                : ADVICE_QUESTION.equals(asked)
                        ? "조언이다. 이 조언 하나만 말투만 바꿔 옮긴다. 다른 조언, 볼 곳, 사람을 덧붙이지 않는다" : null;
        List<VoiceRequest.Fact> deliver = replies.stream()
                .map(l -> new VoiceRequest.Fact(l.revealed().isEmpty() ? "" : l.revealed().getFirst(), "", l.text(),
                        intro != null ? intro : noteFor(who, l)))
                .toList();
        List<VoiceRequest.Fact> said = saidFacts(turn.npcId()).stream().filter(f -> !now.contains(f.id())).toList();
        List<Line> lines = talk(turn.npcId());
        List<VoiceRequest.Turn> history = lines.subList(Math.max(0, turn.from() - limits.historyLines()), turn.from())
                .stream().map(l -> new VoiceRequest.Turn(l.detective(), l.text())).toList();
        VoiceRequest request = new VoiceRequest(who.name(), who.title(), who.description(), who.persona(), who.suspect(),
                map.name() + ". " + caseFile.intro(), map.detective().name(), said, List.of(), history,
                turn.lines().getFirst().text(), deliver);
        // 막힌 감정에는 단서 본문을 넘기지 않는다(본문의 '권한으로만 열린다' 같은 말을 핑계로 삼지 않게)
        boolean locked = replies.stream().anyMatch(l -> l.text().equals(LOCKED_ANALYSIS));
        if (turn.shown() != null && notebook.contains(turn.shown()) && !locked) {
            Clue c = index.clue(turn.shown()).orElseThrow();
            request = request.withShown(new VoiceRequest.Fact(c.clueId(), c.title(), c.text(), null));
        }
        return request;
    }

    /**
     * 대본 대사를 옮길 때 붙이는 설명. 회피 대사는 뜻만 전하게 하고(매번 같은 문장이 되풀이되지 않게),
     * 헛짚은 증거에 받아치는 말은 그 증거를 짚어 받아치게 한다.
     */
    private static String noteFor(Person who, Line l) {
        if (l.mark() == Line.Mark.MISS) {
            return "모순이라며 내민 증거가 네 말과 맞지 않는다고 받아치는 말이다. 이 문장을 그대로 쓰지 않아도 된다. "
                    + "그 증거가 왜 네 말과 상관없는지 네가 아는 것과 증거에 적힌 것만으로 한두 문장으로 받아친다";
        }
        if (l.text().equals(LOCKED_ANALYSIS)) {
            return "네 분야라 볼 수는 있지만, 이것과 이어지는 단서가 더 있어야 알 수 있다는 뜻이다. "
                    + "권한이나 기록이 없다는 핑계는 대지 않는다. 이 문장을 그대로 쓰지 않아도 되고, 앞에서 한 표현을 되풀이하지 않는다";
        }
        if (l.text().equals(who.deflect())) {
            return "모르거나 지금은 더 말할 게 없다는 뜻만 짧게 전한다. 이 문장을 그대로 쓰지 않아도 되고, 앞에서 한 표현을 되풀이하지 않는다";
        }
        return null;
    }

    /**
     * AI가 말투를 입힌 대답으로 이번 차례의 대본 대사를 바꾼다(얻은 단서 표시는 그대로).
     * 그사이 대화가 바뀌었거나 게임이 끝났으면 대본 대사를 그대로 둔다. AI를 부른 횟수에 들어간다.
     *
     * @return 바꿨는지
     */
    public synchronized boolean applyVoice(TalkTurn turn, VoiceReply reply) {
        if (phase != GamePhase.INVESTIGATE || !unchanged(turn)) {
            return false;
        }
        chatCalls++;
        List<String> ids = new ArrayList<>();
        turn.lines().stream().skip(1).forEach(l -> ids.addAll(l.revealed()));
        List<Line> lines = talk(turn.npcId());
        boolean miss = turn.lines().stream().anyMatch(l -> l.mark() == Line.Mark.MISS);
        lines.subList(turn.from() + 1, turn.to()).clear();
        lines.add(Line.npc(reply.text(), ids, miss ? Line.Mark.MISS : Line.Mark.NONE));
        return true;
    }

    private boolean unchanged(TalkTurn turn) {
        List<Line> lines = talk(turn.npcId());
        return lines.size() == turn.to() && lines.subList(turn.from(), turn.to()).equals(turn.lines());
    }

    /** 그 인물이 이미 한 말: 수첩에 있는 그 인물의 증언과 감정 결과. */
    private List<VoiceRequest.Fact> saidFacts(String npcId) {
        List<VoiceRequest.Fact> said = new ArrayList<>();
        for (String id : notebook) {
            Clue c = index.clue(id).orElseThrow();
            boolean mine = index.speaker(id).filter(npcId::equals).isPresent()
                    || (c.source().type() == SourceType.ANALYSIS && npcId.equals(c.source().npcId()));
            if (mine) {
                String note = isBroken(id) ? "증거로 반박당해 번복한 말" : null;
                said.add(new VoiceRequest.Fact(id, c.title(), c.text(), note));
            }
        }
        return said;
    }

    // ------------------------------------------------------------------ 자유 질문(AI)

    /**
     * 자유 질문 준비: 확인하고, 그 인물에게 걸어가고, AI에 넘길 재료를 만든다. 대화 기록은 아직 바꾸지 않는다.
     * AI 호출은 잠금 밖에서 하고 {@link #applyChat}으로 결과를 반영한다.
     */
    public synchronized VoiceRequest prepareChat(String npcId, String message, ChatLimits limits) {
        requirePhase(GamePhase.INVESTIGATE);
        Person who = person(npcId);
        String text = message == null ? "" : message.strip();
        if (text.isEmpty() || text.length() > limits.maxMessageLength()) {
            throw new GameRuleException(RuleViolation.BAD_MESSAGE,
                    "질문은 1~%d자로 해야 한다".formatted(limits.maxMessageLength()));
        }
        if (chatCalls >= limits.maxCallsPerGame()) {
            throw new GameRuleException(RuleViolation.AI_LIMIT,
                    "이번 게임의 자유 질문 %d번을 모두 썼다".formatted(limits.maxCallsPerGame()));
        }
        walkTo(who.roomId());

        List<VoiceRequest.Fact> said = saidFacts(npcId);
        List<VoiceRequest.Fact> revealable = chatRevealable(npcId).stream()
                .map(c -> new VoiceRequest.Fact(c.clueId(), c.title(), c.text(), null))
                .toList();
        List<Line> lines = talk(npcId);
        List<VoiceRequest.Turn> history = lines.subList(Math.max(0, lines.size() - limits.historyLines()), lines.size())
                .stream().map(l -> new VoiceRequest.Turn(l.detective(), l.text())).toList();
        return new VoiceRequest(who.name(), who.title(), who.description(), who.persona(), who.suspect(),
                map.name() + ". " + caseFile.intro(), map.detective().name(), said, revealable, history, text);
    }

    /** AI의 대답을 대화에 남기고, 털어놓은 말 중 지금 털어놓을 수 있는 것만 수첩에 기록한다. @return 새로 얻은 단서 id */
    public synchronized List<String> applyChat(String npcId, String message, VoiceReply reply) {
        requirePhase(GamePhase.INVESTIGATE);
        Person who = person(npcId);
        chatCalls++;
        List<Clue> accepted = chatRevealable(npcId).stream()
                .filter(c -> reply.reveal().contains(c.clueId()))
                .toList();
        reveal(accepted);
        talk(npcId).add(Line.detective(message.strip()));
        talk(npcId).add(Line.npc(reply.text(), ids(accepted), Line.Mark.NONE));
        return ids(accepted);
    }

    public synchronized int chatCalls() {
        return chatCalls;
    }

    /** 자유 질문으로 털어놓을 수 있는 말: 그 인물의 주제·단서 질문으로 지금 얻을 수 있는 것과 같다. */
    private List<Clue> chatRevealable(String npcId) {
        return obtainable(c -> c.source().type() == SourceType.TALK && npcId.equals(c.source().npcId()));
    }

    // ------------------------------------------------------------------ 모순 지적

    /**
     * 용의자의 증언에 증거를 내민다. 맞으면 증언이 깨지고 자백이 나온다. 틀리면 신뢰도 -1.
     *
     * @return 깨졌으면 true
     */
    /**
     * 모순 지적을 채팅 한 차례로 돌려준다(헛짚었을 때 AI가 받아치는 말에 말투를 입히도록). 깼으면 대사는 대본 그대로다.
     */
    public synchronized TalkTurn contradictTurn(String statementId, String evidenceId) {
        String npcId = index.speaker(statementId).orElse(null);
        int from = npcId == null ? 0 : talk(npcId).size();
        contradict(statementId, evidenceId);
        List<Line> lines = talk(npcId);
        return new TalkTurn(npcId, from, lines.subList(from, lines.size()), evidenceId);
    }

    public synchronized boolean contradict(String statementId, String evidenceId) {
        requirePhase(GamePhase.INVESTIGATE);
        Clue statement = inNotebook(statementId);
        Clue evidence = inNotebook(evidenceId);
        Person who = index.speaker(statementId).map(people::get).orElse(null);
        if (!statement.isTestimony() || who == null || !who.suspect()) {
            throw new GameRuleException(RuleViolation.NOT_A_STATEMENT, "용의자의 증언이 아니다: " + statement.title());
        }
        if (statementId.equals(evidenceId)) {
            throw new GameRuleException(RuleViolation.SAME_CLUE, "증언 자신을 증거로 낼 수 없다");
        }
        Optional<Contradiction> x = index.contradictionOn(statementId);
        if (isBroken(statementId)) {
            throw new GameRuleException(RuleViolation.ALREADY_BROKEN, "이미 깨진 증언이다: " + statement.title());
        }
        if (missed.getOrDefault(statementId, Set.of()).contains(evidenceId)) {
            throw new GameRuleException(RuleViolation.ALREADY_TRIED, "이미 내밀었다가 헛짚은 증거다: " + evidence.title());
        }
        walkTo(who.roomId());
        List<Line> talk = talk(who.npcId());
        talk.add(Line.detective("그 말과 맞지 않는 증거가 있습니다.\n증언: %s\n증거: %s"
                .formatted(statement.title(), evidence.title())));

        if (x.isPresent() && x.get().evidence().contains(evidenceId)) {
            breakWith(x.get(), talk);
            return true;
        }
        missed.computeIfAbsent(statementId, k -> new HashSet<>()).add(evidenceId);
        missWith(who, talk);
        return false;
    }

    /**
     * 채팅의 [모순 지적]: 증거를 첨부하고 할 말을 써서 그 사람에게 내민다. 어느 증언과 어긋나는지는 고르지 않는다.
     * 그 사람의 아직 깨지지 않은 증언(수첩에 있는 것) 중 이 증거로 깨지는 것이 있으면 깨고(반응과 털어놓은 말),
     * 없으면 헛짚음(신뢰도 -1, 받아치는 말). 판정은 사건 데이터로만 한다.
     *
     * @param message 탐정이 쓴 말(비면 기본 말)
     * @return 이번 차례(헛짚었을 때 AI가 받아치는 말에 말투를 입힌다)
     */
    public synchronized TalkTurn pointOut(String npcId, String evidenceId, String message) {
        requirePhase(GamePhase.INVESTIGATE);
        Person who = person(npcId);
        if (!who.suspect()) {
            throw new GameRuleException(RuleViolation.NOT_A_SUSPECT, "용의자에게만 모순을 지적할 수 있다: " + who.name());
        }
        Clue evidence = inNotebook(evidenceId);
        if (missedOn.getOrDefault(npcId, Set.of()).contains(evidenceId)) {
            throw new GameRuleException(RuleViolation.ALREADY_TRIED,
                    "이미 %s에게 내밀었다가 헛짚은 증거다: %s".formatted(who.name(), evidence.title()));
        }
        Optional<Contradiction> hit = caseFile.contradictions().stream()
                .filter(x -> notebook.contains(x.statementId()) && !broken.contains(x.contradictionId())
                        && !x.statementId().equals(evidenceId)
                        && index.speaker(x.statementId()).filter(npcId::equals).isPresent()
                        && x.evidence().contains(evidenceId))
                .findFirst();
        walkTo(who.roomId());
        List<Line> talk = talk(npcId);
        int from = talk.size();
        String said = message == null || message.isBlank() ? "이건 당신 말과 맞지 않습니다." : message.strip();
        talk.add(Line.detective("%s (%s)".formatted(said, evidence.title())));
        if (hit.isPresent()) {
            breakWith(hit.get(), talk);
        } else {
            missedOn.computeIfAbsent(npcId, k -> new HashSet<>()).add(evidenceId);
            missWith(who, talk);
        }
        return new TalkTurn(npcId, from, talk.subList(from, talk.size()), evidenceId);
    }

    /** 모순을 깬다: 반응(깼다 표시)과 털어놓은 말을 남기고 털어놓은 말을 수첩에 적는다 */
    private void breakWith(Contradiction x, List<Line> talk) {
        broken.add(x.contradictionId());
        talk.add(Line.npc(x.reaction(), List.of(), Line.Mark.BROKEN));
        List<Clue> confessions = index.confessions(x.contradictionId()).stream()
                .filter(c -> !notebook.contains(c.clueId())).toList();
        reveal(confessions);
        confessions.forEach(c -> talk.add(Line.npc(c.text(), List.of(c.clueId()), Line.Mark.NONE)));
    }

    /** 헛짚었다: 신뢰도 -1과 받아치는 말. 신뢰도를 다 잃으면 끝난다 */
    private void missWith(Person who, List<Line> talk) {
        credibility--;
        talk.add(Line.npc(who.retort(), List.of(), Line.Mark.MISS));
        if (credibility <= 0) {
            end(Verdict.Ending.CREDIBILITY_LOST, null);
        }
    }

    // ------------------------------------------------------------------ 최종 추궁(최후의 반론)

    /**
     * 용의자를 범인으로 지목한다. 누구를 지목해도 대결(CONFRONT)이 시작되고 그 사람이 반론한다.
     * 범인이 아니면 그 반론은 어떤 증거로도 깨지지 않는다. 지목이 맞았는지는 반론을 깨거나 게임이 끝나야 알 수 있다.
     * 물러났다가 범인을 다시 지목하면 깬 반론 다음부터 이어 간다.
     */
    public synchronized void accuse(String npcId) {
        requirePhase(GamePhase.ACCUSE);
        Person accused = people.get(npcId);
        if (accused == null || !accused.suspect()) {
            throw new GameRuleException(RuleViolation.NOT_A_SUSPECT, "용의자가 아님: " + npcId);
        }
        transition(GamePhase.CONFRONT);
        accusedNpcId = npcId;
        accusedFrom = confrontLines.size();
        if (accusedIsCulprit() && rebuttalIndex < 0) {
            rebuttalIndex = 0;
        }
        confrontLines.add(ConfrontLine.claimBy(npcId, currentClaim()));
    }

    /**
     * 대결 한 차례: confrontLines의 [from, from + lines.size())에 남긴 말. 첫 줄은 탐정의 말(내민 증거 제목을 덧붙임),
     * 둘째 줄은 지목당한 사람이 받아친 말(깨진 대답이나 헛짚은 증거에 받아친 말), 그 뒤는 다음 반론이나 자백.
     * AI가 받아친 말에 말투를 입힐 때 이 범위가 그대로인지 확인한다.
     *
     * @param claim 증거를 내밀 때 지목당한 사람이 내세우던 반론
     */
    public record ConfrontTurn(int from, List<ConfrontLine> lines, String evidenceId, String claim) {

        public ConfrontTurn {
            lines = List.copyOf(lines);
        }

        int to() {
            return from + lines.size();
        }
    }

    /** 지금 반론에 증거를 내민다({@link #present}에서 탐정의 말 없이). @return 게임이 끝났으면 결과 */
    public synchronized Optional<Verdict> rebut(String evidenceId) {
        present(evidenceId, null);
        return Optional.ofNullable(verdict);
    }

    /**
     * 지금 반론에 증거를 내민다. 범인의 반론을 깨면 다음 반론(마지막이면 자백·해결), 아니면 신뢰도 -1.
     * 범인이 아닌 사람에게는 어떤 증거도 맞지 않고, 범인에게 틀린 증거를 낸 것과 똑같이 보인다.
     * 판정은 내민 증거로만 하고, 탐정의 말은 대사로만 남긴다. AI가 쓸 수 있으면 {@link #prepareConfrontVoice}·
     * {@link #applyConfrontVoice}로 받아친 말에 말투를 입힌다(대본 대사가 먼저 남아 AI가 실패해도 이어진다).
     *
     * @param message 탐정이 직접 쓴 말(비면 "이걸 보십시오.")
     */
    public synchronized ConfrontTurn present(String evidenceId, String message) {
        requirePhase(GamePhase.CONFRONT);
        Clue evidence = inNotebook(evidenceId);
        Set<String> tried = rebuttalMissed.computeIfAbsent(stageKey(), k -> new HashSet<>());
        if (tried.contains(evidenceId)) {
            throw new GameRuleException(RuleViolation.ALREADY_TRIED, "이미 내밀었다가 헛짚은 증거다: " + evidence.title());
        }
        presentations++;
        int from = confrontLines.size();
        String claim = currentClaim();
        Person accused = people.get(accusedNpcId);
        String say = message == null || message.isBlank() ? "이걸 보십시오." : message.strip();
        confrontLines.add(ConfrontLine.byDetective("%s (%s)".formatted(say, evidence.title())));
        if (accusedIsCulprit() && currentRebuttal().evidence().contains(evidenceId)) {
            Rebuttal r = currentRebuttal();
            confrontLines.add(ConfrontLine.by(accusedNpcId, r.reply(), Line.Mark.BROKEN));
            rebuttalIndex++;
            if (rebuttalIndex >= caseFile.truth().rebuttals().size()) {
                confrontLines.add(ConfrontLine.by(accusedNpcId, caseFile.truth().confession()));
                end(Verdict.Ending.SOLVED, accusedNpcId);
            } else {
                confrontLines.add(ConfrontLine.claimBy(accusedNpcId, currentRebuttal().claim()));
            }
        } else {
            tried.add(evidenceId);
            credibility--;
            confrontLines.add(ConfrontLine.by(accusedNpcId, accused.retort(), Line.Mark.MISS));
            if (credibility <= 0) {
                endConfrontation();
            }
        }
        return new ConfrontTurn(from, confrontLines.subList(from, confrontLines.size()), evidenceId, claim);
    }

    /**
     * 받아친 말에 AI가 말투를 입힐 재료. 이번 차례가 그대로이고 AI 횟수가 남았을 때만 만든다(아니면 null).
     * 대본으로 정해진 받아친 말, 지목당한 뒤 내세우던 반론, 탐정의 말과 내민 증거, 그 사람이 이미 한 말만 넣는다.
     * 범인인지, 다음 반론, 반론을 깰 증거, 자백은 넣지 않는다. 게임이 이 차례로 끝났어도 마무리 장면에 쓰도록 입힌다.
     */
    public synchronized VoiceRequest prepareConfrontVoice(ConfrontTurn turn, ChatLimits limits) {
        if (chatCalls >= limits.maxCallsPerGame() || !unchanged(turn)) {
            return null;
        }
        ConfrontLine said = turn.lines().get(1);
        Clue shown = index.clue(turn.evidenceId()).orElseThrow();
        return confrontRequest(person(said.npcId()), turn.from(), limits, turn.lines().getFirst().text(),
                List.of(new VoiceRequest.Fact("", "", said.text(), null)),
                new VoiceRequest.Accusation(turn.claim(), new VoiceRequest.Fact(shown.clueId(), shown.title(), shown.text(), null)));
    }

    /**
     * AI가 말투를 입힌 말로 이번 차례의 받아친 말을 바꾼다(깨짐·헛짚음 표시는 그대로). 그사이 대결이 바뀌었으면 그대로 둔다.
     * AI를 부른 횟수에 들어간다. @return 바꿨는지
     */
    public synchronized boolean applyConfrontVoice(ConfrontTurn turn, VoiceReply reply) {
        if (!unchanged(turn)) {
            return false;
        }
        chatCalls++;
        int i = turn.from() + 1;
        confrontLines.set(i, confrontLines.get(i).withText(reply.text()));
        return true;
    }

    private boolean unchanged(ConfrontTurn turn) {
        return confrontLines.size() == turn.to()
                && confrontLines.subList(turn.from(), turn.to()).equals(turn.lines());
    }

    /**
     * 대결 중 증거 없이 하는 말 준비. AI가 지목당한 사람을 연기해 받아친다. 털어놓을 말은 없고 판정·신뢰도 변화도 없다.
     * AI 호출은 잠금 밖에서 하고 {@link #applyConfrontTalk}로 결과를 반영한다.
     */
    public synchronized VoiceRequest prepareConfrontTalk(String message, ChatLimits limits) {
        requirePhase(GamePhase.CONFRONT);
        String text = message == null ? "" : message.strip();
        if (text.isEmpty() || text.length() > limits.maxMessageLength()) {
            throw new GameRuleException(RuleViolation.BAD_MESSAGE,
                    "할 말은 1~%d자로 해야 한다".formatted(limits.maxMessageLength()));
        }
        if (chatCalls >= limits.maxCallsPerGame()) {
            throw new GameRuleException(RuleViolation.AI_LIMIT,
                    "이번 게임에서 직접 말할 수 있는 %d번을 모두 썼다".formatted(limits.maxCallsPerGame()));
        }
        return confrontRequest(people.get(accusedNpcId), confrontLines.size(), limits, text, List.of(),
                new VoiceRequest.Accusation(currentClaim(), null));
    }

    /**
     * 증거 없이 한 말과 AI의 대답을 대결에 남긴다. 그사이 다른 사람을 지목했거나 대결이 끝났으면 받지 않는다.
     *
     * @param npcId 말을 걸 때 지목해 있던 사람
     */
    public synchronized void applyConfrontTalk(String npcId, String message, VoiceReply reply) {
        requirePhase(GamePhase.CONFRONT);
        if (!npcId.equals(accusedNpcId)) {
            throw new GameRuleException(RuleViolation.WRONG_PHASE, "그사이 다른 사람을 지목했다");
        }
        chatCalls++;
        confrontLines.add(ConfrontLine.byDetective(message.strip()));
        confrontLines.add(ConfrontLine.by(accusedNpcId, reply.text()));
    }

    /** 지목당한 사람을 연기할 재료: 이미 한 말(수첩의 그 사람 증언), 이번 대결에서 오간 최근 말, 지금 반론. */
    private VoiceRequest confrontRequest(Person who, int upTo, ChatLimits limits, String message,
                                         List<VoiceRequest.Fact> deliver, VoiceRequest.Accusation accusation) {
        List<VoiceRequest.Turn> history = confrontLines.subList(Math.max(accusedFrom, upTo - limits.historyLines()), upTo)
                .stream().map(l -> new VoiceRequest.Turn(l.detective(), l.text())).toList();
        return new VoiceRequest(who.name(), who.title(), who.description(), who.persona(), who.suspect(),
                map.name() + ". " + caseFile.intro(), map.detective().name(), saidFacts(who.npcId()), List.of(), history,
                message, deliver, accusation);
    }

    /**
     * 대결에서 물러나 다시 조사한다. 신뢰도 1을 잃고, 깬 반론과 헛짚은 증거는 그대로 남는다.
     * 다시 지목하러 가면 누구를 지목할지 다시 고른다({@link #beginAccusation()}). 범인을 다시 지목하면 깬 반론 다음부터.
     * 내밀 증거가 없거나 지목이 틀린 것 같을 때 빠져나가는 길이다. 마지막 신뢰도였으면 수사에서 빠진다.
     *
     * @return 게임이 끝났으면 결과
     */
    public synchronized Optional<Verdict> retreat() {
        requirePhase(GamePhase.CONFRONT);
        credibility--;
        confrontLines.add(ConfrontLine.byDetective("…조금 더 알아보고 오겠습니다."));
        if (credibility <= 0) {
            return Optional.of(endConfrontation());
        }
        transition(GamePhase.INVESTIGATE);
        return Optional.empty();
    }

    /** 대결 중 신뢰도를 다 잃었다. 범인이 아닌 사람과 맞서던 중이면 엉뚱한 사람을 지목한 것으로 끝난다. */
    private Verdict endConfrontation() {
        return end(accusedIsCulprit() ? Verdict.Ending.CREDIBILITY_LOST : Verdict.Ending.WRONG_CULPRIT, accusedNpcId);
    }

    private boolean accusedIsCulprit() {
        return caseFile.truth().culpritNpcId().equals(accusedNpcId);
    }

    private Rebuttal currentRebuttal() {
        return caseFile.truth().rebuttals().get(rebuttalIndex);
    }

    private Defense defenseOf(String npcId) {
        return caseFile.truth().defenses().stream().filter(d -> d.npcId().equals(npcId)).findFirst()
                .orElseThrow(() -> new IllegalStateException("지목당했을 때의 반론이 없음: " + npcId));
    }

    /** 헛짚은 증거를 모으는 칸: 지목한 사람과 그 사람의 지금 반론 */
    private String stageKey() {
        return accusedNpcId + "#" + stageIndex();
    }

    private Verdict end(Verdict.Ending ending, String accusedNpcId) {
        transition(GamePhase.REVEAL);
        verdict = new Verdict(ending, accusedNpcId, presentations);
        return verdict;
    }

    // ------------------------------------------------------------------ 실패한 뒤

    /**
     * 실패한 판을 조사로 돌아가 다시 한다. 모은 단서, 깬 모순, 나눈 대화는 그대로 두고 신뢰도를 다시 채운다.
     * 최후의 반론은 처음부터 다시 한다(깬 반론도 다시 깨야 한다). 진상을 본 판이나 해결한 판은 다시 할 수 없다.
     */
    public synchronized void retry() {
        requireFailed();
        retries++;
        credibility = MAX_CREDIBILITY;
        verdict = null;
        accusedNpcId = null;
        accusedFrom = 0;
        rebuttalIndex = -1;
        confrontLines.clear();
        rebuttalMissed.clear();
        presentations = 0;
        transition(GamePhase.INVESTIGATE);
    }

    /** 실패한 판의 진상을 본다. 그 뒤로는 다시 할 수 없다. */
    public synchronized void giveUp() {
        requireFailed();
        gaveUp = true;
    }

    private void requireFailed() {
        requirePhase(GamePhase.REVEAL);
        if (verdict.solved() || gaveUp) {
            throw new GameRuleException(RuleViolation.WRONG_PHASE, "해결했거나 진상을 본 판은 다시 할 수 없다");
        }
    }

    /** 실패로 끝났고 아직 진상을 보지 않았는지(재도전할 수 있다). */
    public synchronized boolean failed() {
        return phase == GamePhase.REVEAL && !verdict.solved() && !gaveUp;
    }

    /** 실패한 뒤 다시 한 횟수. */
    public synchronized int retries() {
        return retries;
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

    public CaseIndex index() {
        return index;
    }

    public synchronized GamePhase phase() {
        return phase;
    }

    public synchronized int credibility() {
        return credibility;
    }

    public synchronized String roomId() {
        return roomId;
    }

    /** 수첩의 단서 id(얻은 순서). */
    public synchronized List<String> notebook() {
        return List.copyOf(notebook);
    }

    public synchronized boolean knows(String clueId) {
        return notebook.contains(clueId);
    }

    public Map<String, Person> people() {
        return Collections.unmodifiableMap(people);
    }

    public Person person(String npcId) {
        Person p = people.get(npcId);
        if (p == null) {
            throw new GameRuleException(RuleViolation.UNKNOWN_NPC, "없는 인물: " + npcId);
        }
        return p;
    }

    /** 이 인물과 나눈 대화(복사본). */
    public synchronized List<Line> conversation(String npcId) {
        return List.copyOf(conversations.getOrDefault(npcId, List.of()));
    }

    /** 가장 최근에 조사 지점을 살핀 결과(조사한 적이 없으면 null). */
    public synchronized Finding finding() {
        return finding;
    }

    /**
     * 조사 지점을 살핀 결과. 조사 결과 창이 새 단서마다 한 장씩 보여 준다.
     *
     * @param seq     몇 번째로 살핀 것인지(1부터). 화면이 새 결과인지 가린다
     * @param text    "이름 조사:" 머리 뒤에 단서마다 발견 장면과 "· 본문", 끝에 아직 얻을 수 없는 단서의 실마리.
     *                단서가 없으면 "이름: 결과" 한 줄
     * @param clueIds 이번에 새로 얻은 단서
     */
    public record Finding(int seq, String pointId, String text, List<String> clueIds) {

        public Finding {
            clueIds = List.copyOf(clueIds);
        }
    }

    /** 이 증언이 깨졌는지. 깨지기 전에는 거짓인지 아닌지 알려 주지 않는다. */
    public synchronized boolean isBroken(String statementId) {
        return index.contradictionOn(statementId).map(x -> broken.contains(x.contradictionId())).orElse(false);
    }

    public synchronized Set<String> brokenContradictions() {
        return Set.copyOf(broken);
    }

    /** 함정 용의자의 거짓말을 깨서 혐의가 풀렸는지. */
    public synchronized boolean isCleared(String npcId) {
        return caseFile.contradictions().stream()
                .filter(x -> Boolean.TRUE.equals(x.clears()) && broken.contains(x.contradictionId()))
                .anyMatch(x -> index.speaker(x.statementId()).filter(npcId::equals).isPresent());
    }

    /** 이 증언에 내밀었다가 헛짚은 증거 id. */
    /** 이 사람에게 [모순 지적]으로 내밀었다가 헛짚은 증거 */
    public synchronized Set<String> missedOn(String npcId) {
        return Set.copyOf(missedOn.getOrDefault(npcId, Set.of()));
    }

    public synchronized Set<String> missedEvidence(String statementId) {
        return Set.copyOf(missed.getOrDefault(statementId, Set.of()));
    }

    /** 범인의 지금 반론 번호(0부터). 범인을 지목한 적이 없으면 -1, 다 깼으면 반론 수. */
    public synchronized int rebuttalIndex() {
        return rebuttalIndex;
    }

    /** 마지막으로 지목한 용의자(지목한 적이 없으면 null). */
    public synchronized String accusedNpcId() {
        return accusedNpcId;
    }

    /**
     * 대결의 지금 반론 자리(0부터). 범인이 아닌 사람은 늘 0이라 범인의 첫 반론과 같은 번호·이름표로 보인다.
     * 범인의 반론을 다 깨고 끝났으면 마지막 반론에 머문다.
     */
    public synchronized int stageIndex() {
        if (!accusedIsCulprit()) {
            return 0;
        }
        return Math.min(rebuttalIndex, caseFile.truth().rebuttals().size() - 1);
    }

    /** 지목당한 사람의 지금 반론 대사. */
    public synchronized String currentClaim() {
        return accusedIsCulprit() ? caseFile.truth().rebuttals().get(stageIndex()).claim()
                : defenseOf(accusedNpcId).claim();
    }

    /** 대결에서 물러난 뒤 아직 다시 지목하지 않았는지(조사 중이거나 다시 고르는 중). */
    public synchronized boolean confrontPaused() {
        return (phase == GamePhase.INVESTIGATE || phase == GamePhase.ACCUSE) && accusedNpcId != null;
    }

    /** 대결에서 오간 말(복사본). 지목한 사람이 바뀌어도 한 줄로 이어진다. */
    public synchronized List<ConfrontLine> confrontLines() {
        return List.copyOf(confrontLines);
    }

    /** 지금 반론에 내밀었다가 헛짚은 증거 id. */
    public synchronized Set<String> missedRebuttalEvidence() {
        return Set.copyOf(rebuttalMissed.getOrDefault(stageKey(), Set.of()));
    }

    public synchronized Verdict verdict() {
        return verdict;
    }

    public synchronized Progress pointProgress(String pointId) {
        if (!investigated.contains(pointId)) {
            return Progress.NOT_YET;
        }
        boolean more = !obtainable(c -> c.source().type() == SourceType.POINT
                && pointId.equals(c.source().pointId())).isEmpty();
        return more ? Progress.NEW_LEAD : Progress.DONE;
    }

    /**
     * 그 주제로 더 물을 것이 없는지. 그 주제로 얻는 증언을 모두 얻었으면(추천 질문으로든 직접 물어서든) 다 쓴 주제다.
     * 그 주제로 얻을 증언이 없는 주제(물으면 말을 돌린다)는 한 번 물으면 다 쓴 주제다. 추천 질문에서 이런 주제는 뺀다.
     */
    public synchronized boolean topicSpent(String npcId, Topic topic) {
        List<String> clues = index.clues().values().stream()
                .filter(c -> c.source().type() == SourceType.TALK && npcId.equals(c.source().npcId())
                        && c.source().topic() == topic)
                .map(Clue::clueId)
                .toList();
        return clues.isEmpty() ? asked.getOrDefault(npcId, Set.of()).contains(topic) : notebook.containsAll(clues);
    }

    public synchronized Progress topicProgress(String npcId, Topic topic) {
        if (!asked.getOrDefault(npcId, Set.of()).contains(topic)) {
            return Progress.NOT_YET;
        }
        boolean more = !obtainable(c -> c.source().type() == SourceType.TALK && npcId.equals(c.source().npcId())
                && c.source().topic() == topic).isEmpty();
        return more ? Progress.NEW_LEAD : Progress.DONE;
    }

    // ------------------------------------------------------------------ 내부

    private List<Line> talk(String npcId) {
        return conversations.computeIfAbsent(npcId, k -> new ArrayList<>());
    }

    private Clue inNotebook(String clueId) {
        if (clueId == null || !notebook.contains(clueId)) {
            throw new GameRuleException(RuleViolation.CLUE_NOT_IN_NOTEBOOK, "수첩에 없는 단서: " + clueId);
        }
        return index.clue(clueId).orElseThrow();
    }

    /** 조건에 맞고, 아직 수첩에 없고, 선행 단서를 모두 가진 단서(데이터 순서). */
    private List<Clue> obtainable(Predicate<Clue> match) {
        List<Clue> out = new ArrayList<>();
        for (Clue c : index.clues().values()) {
            if (match.test(c) && !notebook.contains(c.clueId()) && notebook.containsAll(c.requires())
                    && sourceReady(c.source())) {
                out.add(c);
            }
        }
        return out;
    }

    /** about/input은 수첩에 있어야 하고, BREAK는 직접 모순을 깨야 나온다. */
    private boolean sourceReady(ClueSource s) {
        return switch (s.type()) {
            case POINT -> true;
            case TALK -> s.about() == null || notebook.contains(s.about());
            case ANALYSIS -> notebook.contains(s.input());
            case BREAK -> false;
        };
    }

    private void reveal(List<Clue> found) {
        found.forEach(c -> notebook.add(c.clueId()));
    }

    /** 그 방으로 걸어간다(맵에서는 걸어서 오가므로 길은 따로 남기지 않는다). */
    private void walkTo(String target) {
        roomId = target;
    }

    private void requirePhase(GamePhase expected) {
        if (phase != expected) {
            throw new GameRuleException(RuleViolation.WRONG_PHASE,
                    "지금은 %s 단계가 아니다(현재 %s)".formatted(expected, phase));
        }
    }

    private void transition(GamePhase next) {
        if (!phase.canTransitionTo(next)) {
            throw new IllegalStateException("허용되지 않은 전이: %s → %s".formatted(phase, next));
        }
        phase = next;
    }

    private static List<String> ids(List<Clue> found) {
        return found.stream().map(Clue::clueId).toList();
    }
}

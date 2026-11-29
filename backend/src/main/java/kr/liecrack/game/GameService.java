package kr.liecrack.game;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Consumer;
import kr.liecrack.ai.NpcVoice;
import kr.liecrack.ai.VoiceException;
import kr.liecrack.ai.VoiceReply;
import kr.liecrack.ai.VoiceRequest;
import kr.liecrack.game.view.GameView;
import kr.liecrack.game.view.GameViewMapper;
import kr.liecrack.scenario.ScenarioRegistry;
import kr.liecrack.scenario.model.CaseFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 진행 중인 게임을 메모리에 보관한다(서버 재시작 시 사라짐). 오래 쉰 게임과 상한을 넘는 게임은 {@link GameStore}가 지운다.
 */
@Service
public class GameService {

    private static final Logger log = LoggerFactory.getLogger(GameService.class);

    private final ScenarioRegistry scenarios;
    private final NpcVoice voice;
    private final ChatLimits limits;
    private final GameStore games;
    private final GameViewMapper mapper = new GameViewMapper();

    @Autowired
    public GameService(ScenarioRegistry scenarios, NpcVoice voice,
                       @Value("${game.ai.max-calls-per-game}") int maxCalls,
                       @Value("${game.ai.max-message-length}") int maxLength,
                       @Value("${game.ai.history-lines}") int historyLines,
                       @Value("${game.idle-minutes}") int idleMinutes,
                       @Value("${game.max-games}") int maxGames) {
        this(scenarios, voice, new ChatLimits(maxCalls, maxLength, historyLines),
                new GameStore(Duration.ofMinutes(idleMinutes), maxGames, Clock.systemUTC()));
    }

    /** 테스트용: 만료·상한은 배포 기본값(2시간, 2,000개). */
    GameService(ScenarioRegistry scenarios, NpcVoice voice, int maxCalls, int maxLength, int historyLines) {
        this(scenarios, voice, maxCalls, maxLength, historyLines, 120, 2000);
    }

    GameService(ScenarioRegistry scenarios, NpcVoice voice, ChatLimits limits, GameStore games) {
        this.scenarios = scenarios;
        this.voice = voice;
        this.limits = limits;
        this.games = games;
    }

    public GameView create(String caseId) {
        CaseFile c = scenarios.cases().get(caseId);
        if (c == null) {
            throw new NotFoundException("없는 사건: " + caseId);
        }
        String id = UUID.randomUUID().toString();
        Game game = new Game(id, c, scenarios.maps().get(c.mapId()));
        games.put(id, game);
        return view(game);
    }

    public GameView view(String gameId) {
        return view(find(gameId));
    }

    /** 게임에 행동을 적용하고 바뀐 화면을 돌려준다. 행동과 화면 생성은 같은 잠금 안에서 일어난다. */
    public GameView act(String gameId, Consumer<Game> action) {
        Game game = find(gameId);
        synchronized (game) {
            action.accept(game);
            return mapper.toView(game, aiEnabled());
        }
    }

    /**
     * 대화(채팅). 추천 질문(주제 이름 또는 {@link Game#ADVICE})이나 수첩 단서를 붙인 말은 사건 데이터로 답과
     * 수첩 기록이 먼저 정해지고, AI가 쓸 수 있으면 그 대사에 인물의 말투만 입힌다. AI가 실패하거나 횟수를 다 쓰면
     * 대본 대사를 그대로 둔다(게임이 막히지 않는다). 문장만 보내면 {@link #chat} 자유 질문이다.
     */
    public GameView talk(String gameId, String npcId, String message, String suggestion, String clueId) {
        if (suggestion == null && clueId == null) {
            return chat(gameId, npcId, message);
        }
        if (message != null && message.strip().length() > limits.maxMessageLength()) {
            throw new GameRuleException(RuleViolation.BAD_MESSAGE,
                    "질문은 %d자까지 쓸 수 있다".formatted(limits.maxMessageLength()));
        }
        Game game = find(gameId);
        Game.TalkTurn turn;
        VoiceRequest request = null;
        synchronized (game) {
            turn = game.scriptedTalk(npcId, suggestion, clueId, message);
            if (voice.available()) {
                request = game.prepareVoice(turn, limits);
            }
        }
        voiceTurn(gameId, game, turn, request);
        return view(game);
    }

    /**
     * 모순 지적. 맞으면 대본 그대로(반응과 털어놓은 말), 헛짚었으면 받아치는 말에 AI가 그 증거를 짚은 말투를 입힌다.
     */
    public GameView contradict(String gameId, String statementId, String evidenceId) {
        return voicedMiss(gameId, g -> g.contradictTurn(statementId, evidenceId));
    }

    /** 채팅의 [모순 지적]: 증거를 첨부한 말로 그 사람의 증언 중 어긋나는 것을 짚는다. 헛짚으면 받아치는 말에 AI 말투를 입힌다. */
    public GameView pointOut(String gameId, String npcId, String evidenceId, String message) {
        if (message != null && message.strip().length() > limits.maxMessageLength()) {
            throw new GameRuleException(RuleViolation.BAD_MESSAGE,
                    "할 말은 %d자까지 쓸 수 있다".formatted(limits.maxMessageLength()));
        }
        return voicedMiss(gameId, g -> g.pointOut(npcId, evidenceId, message));
    }

    private GameView voicedMiss(String gameId, java.util.function.Function<Game, Game.TalkTurn> action) {
        Game game = find(gameId);
        Game.TalkTurn turn;
        VoiceRequest request = null;
        synchronized (game) {
            turn = action.apply(game);
            boolean miss = turn.lines().stream().anyMatch(l -> l.mark() == Line.Mark.MISS);
            if (miss && voice.available()) {
                request = game.prepareVoice(turn, limits);
            }
        }
        voiceTurn(gameId, game, turn, request);
        return view(game);
    }

    /** 대본 대사에 AI 말투를 입힌다. 실패하거나 대본보다 지나치게 길면(덧붙인 말) 대본을 그대로 둔다. */
    private void voiceTurn(String gameId, Game game, Game.TalkTurn turn, VoiceRequest request) {
        if (request == null) {
            return;
        }
        try {
            VoiceReply reply = voice.reply(request);
            if (!fits(turn, reply.text())) {
                log.info("말투 입힌 대답이 대본보다 지나치게 길어 대본을 둔다 (game {}, npc {})", gameId, turn.npcId());
                return;
            }
            synchronized (game) {
                game.applyVoice(turn, reply);
            }
        } catch (RuntimeException e) {
            log.warn("말투 입히기 실패, 대본 대사로 둔다 (game {}, npc {}): {}", gameId, turn.npcId(), e.getMessage());
        }
    }

    /** 헛짚은 증거에 받아치는 말은 증거를 짚어 새로 쓰므로 이만큼까지 둔다 */
    static final int MISS_REPLY_MAX = 160;

    /** AI가 옮긴 말이 대본 길이에 맞는지: 대본의 두 배 또는 대본 + 80자까지(헛짚음 받아치기는 160자까지) */
    public static boolean fits(Game.TalkTurn turn, String reply) {
        if (reply == null || reply.isBlank()) {
            return false;
        }
        if (turn.lines().stream().anyMatch(l -> l.mark() == Line.Mark.MISS)) {
            return reply.length() <= MISS_REPLY_MAX;
        }
        int script = turn.lines().stream().skip(1).mapToInt(l -> l.text().length()).sum();
        return reply.length() <= Math.max(script * 2, script + 80);
    }

    /**
     * 자유 질문. AI 호출은 게임 잠금 밖에서 하므로 기다리는 동안에도 화면 조회는 막히지 않는다.
     * AI가 실패하면 횟수를 차감하지 않고 AI_ERROR로 알린다.
     */
    public GameView chat(String gameId, String npcId, String message) {
        if (!voice.available()) {
            throw new GameRuleException(RuleViolation.AI_UNAVAILABLE, "AI가 연결되지 않아 자유 질문을 쓸 수 없다");
        }
        Game game = find(gameId);
        VoiceRequest request;
        synchronized (game) {
            request = game.prepareChat(npcId, message, limits);
        }
        VoiceReply reply;
        try {
            reply = voice.reply(request);
        } catch (VoiceException e) {
            log.warn("자유 질문 실패 (game {}, npc {}): {}", gameId, npcId, e.getMessage());
            throw new GameRuleException(RuleViolation.AI_ERROR,
                    Josa.iGa(request.npcName()) + " 대답하지 못했다. 잠시 뒤 다시 물어보자.");
        }
        synchronized (game) {
            game.applyChat(npcId, message, reply);
            return mapper.toView(game, aiEnabled());
        }
    }

    /**
     * 최후의 반론에 증거를 내민다(탐정이 쓴 말을 함께). 깨졌는지는 내민 증거로 사건 데이터가 먼저 정하고,
     * AI가 쓸 수 있으면 지목당한 사람이 받아친 말에 그 말과 증거에 맞춘 말투를 입힌다. 실패하면 대본 대사를 그대로 둔다.
     */
    public GameView rebut(String gameId, String evidenceId, String message) {
        if (message != null && message.strip().length() > limits.maxMessageLength()) {
            throw new GameRuleException(RuleViolation.BAD_MESSAGE,
                    "할 말은 %d자까지 쓸 수 있다".formatted(limits.maxMessageLength()));
        }
        Game game = find(gameId);
        Game.ConfrontTurn turn;
        VoiceRequest request = null;
        synchronized (game) {
            turn = game.present(evidenceId, message);
            if (voice.available()) {
                request = game.prepareConfrontVoice(turn, limits);
            }
        }
        if (request != null) {
            try {
                VoiceReply reply = voice.reply(request);
                synchronized (game) {
                    game.applyConfrontVoice(turn, reply);
                }
            } catch (RuntimeException e) {
                log.warn("대결 말투 입히기 실패, 대본 대사로 둔다 (game {}): {}", gameId, e.getMessage());
            }
        }
        return view(game);
    }

    /**
     * 최후의 반론 중 증거 없이 하는 말. AI가 지목당한 사람을 연기해 받아친다(판정·신뢰도 변화 없음).
     * AI 호출은 게임 잠금 밖에서 하고, 실패하면 횟수를 차감하지 않고 AI_ERROR로 알린다.
     */
    public GameView confrontTalk(String gameId, String message) {
        if (!voice.available()) {
            throw new GameRuleException(RuleViolation.AI_UNAVAILABLE, "AI가 연결되지 않아 증거 없이 말할 수는 없다");
        }
        Game game = find(gameId);
        VoiceRequest request;
        String npcId;
        synchronized (game) {
            request = game.prepareConfrontTalk(message, limits);
            npcId = game.accusedNpcId();
        }
        VoiceReply reply;
        try {
            reply = voice.reply(request);
        } catch (VoiceException e) {
            log.warn("대결 중 말하기 실패 (game {}, npc {}): {}", gameId, npcId, e.getMessage());
            throw new GameRuleException(RuleViolation.AI_ERROR,
                    Josa.iGa(request.npcName()) + " 대답하지 못했다. 잠시 뒤 다시 말해 보자.");
        }
        synchronized (game) {
            game.applyConfrontTalk(npcId, message, reply);
            return mapper.toView(game, aiEnabled());
        }
    }

    private boolean aiEnabled() {
        return voice.available();
    }

    private GameView view(Game game) {
        synchronized (game) {
            return mapper.toView(game, aiEnabled());
        }
    }

    /** 패키지 안(테스트)에서도 게임을 직접 확인한다. */
    Game find(String gameId) {
        return games.touch(gameId)
                .orElseThrow(() -> new NotFoundException("없는 게임(오래 쉬었거나 서버가 다시 시작됨): " + gameId));
    }
}

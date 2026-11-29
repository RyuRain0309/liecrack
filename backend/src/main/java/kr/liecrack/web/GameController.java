package kr.liecrack.web;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import kr.liecrack.game.GameService;
import kr.liecrack.game.view.GameView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 게임 API. 모든 응답은 그 시점의 {@link GameView}. */
@RestController
@RequestMapping("/api/games")
public class GameController {

    private final GameService games;
    private final RateLimiter createLimiter;

    public GameController(GameService games, @Value("${game.create-per-minute}") int createPerMinute) {
        this.games = games;
        this.createLimiter = new RateLimiter(createPerMinute, Duration.ofMinutes(1), Clock.systemUTC());
    }

    public record CreateGameRequest(String caseId) {
    }

    public record MoveRequest(String roomId) {
    }

    public record InvestigateRequest(String pointId) {
    }

    public record PointOutRequest(String npcId, String evidenceId, String message) {
    }

    public record ContradictRequest(String statementId, String evidenceId) {
    }

    /**
     * @param message    탐정이 쓴 말(추천 질문이면 비워도 된다)
     * @param suggestion 추천 질문 id(주제 이름 또는 ADVICE)
     * @param clueId     함께 내미는 수첩 단서
     */
    public record TalkRequest(String npcId, String message, String suggestion, String clueId) {
    }

    public record AccuseRequest(String culpritNpcId) {
    }

    /** @param message 탐정이 직접 쓴 말(비면 "이걸 보십시오.") */
    public record RebutRequest(String evidenceId, String message) {
    }

    public record ConfrontTalkRequest(String message) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameView create(@RequestBody CreateGameRequest req, HttpServletRequest http) {
        if (!createLimiter.tryAcquire(ClientIp.of(http))) {
            throw new TooManyRequestsException("새 게임을 너무 자주 만들었다. 1분 뒤 다시 시작해 보자.");
        }
        return games.create(req.caseId());
    }

    @GetMapping("/{id}")
    public GameView get(@PathVariable String id) {
        return games.view(id);
    }

    @PostMapping("/{id}/start")
    public GameView start(@PathVariable String id) {
        return games.act(id, g -> g.start());
    }

    @PostMapping("/{id}/move")
    public GameView move(@PathVariable String id, @RequestBody MoveRequest req) {
        return games.act(id, g -> g.move(req.roomId()));
    }

    @PostMapping("/{id}/investigate")
    public GameView investigate(@PathVariable String id, @RequestBody InvestigateRequest req) {
        return games.act(id, g -> g.investigate(req.pointId()));
    }

    /**
     * 대화(채팅). 추천 질문이나 단서를 붙이면 사건 데이터로 답이 정해지고 AI는 말투만 입힌다.
     * 문장만 보내면 AI가 인물을 연기한다(키가 없으면 AI_UNAVAILABLE).
     */
    @PostMapping("/{id}/talk")
    public GameView talk(@PathVariable String id, @RequestBody TalkRequest req) {
        return games.talk(id, req.npcId(), req.message(), req.suggestion(), req.clueId());
    }

    /** 채팅의 [모순 지적]: 증거를 첨부해 그 사람에게 내민다(어느 증언인지는 서버가 찾는다) */
    @PostMapping("/{id}/point-out")
    public GameView pointOut(@PathVariable String id, @RequestBody PointOutRequest req) {
        return games.pointOut(id, req.npcId(), req.evidenceId(), req.message());
    }

    @PostMapping("/{id}/contradict")
    public GameView contradict(@PathVariable String id, @RequestBody ContradictRequest req) {
        return games.contradict(id, req.statementId(), req.evidenceId());
    }

    @PostMapping("/{id}/accusation/begin")
    public GameView beginAccusation(@PathVariable String id) {
        return games.act(id, g -> g.beginAccusation());
    }

    @PostMapping("/{id}/accusation/cancel")
    public GameView cancelAccusation(@PathVariable String id) {
        return games.act(id, g -> g.cancelAccusation());
    }

    /** 범인 지목. 누구를 지목해도 최후의 반론 대결이 시작된다(범인이 아니면 어떤 증거로도 깨지지 않는다). */
    @PostMapping("/{id}/accuse")
    public GameView accuse(@PathVariable String id, @RequestBody AccuseRequest req) {
        return games.act(id, g -> g.accuse(req.culpritNpcId()));
    }

    /** 최후의 반론에서 물러나 다시 조사한다(신뢰도 -1). 다시 지목하러 가면 누구를 지목할지 처음부터 고른다. */
    @PostMapping("/{id}/accusation/retreat")
    public GameView retreat(@PathVariable String id) {
        return games.act(id, g -> g.retreat());
    }

    /** 실패한 판을 조사로 돌아가 다시 한다(단서는 그대로, 신뢰도는 다시 채우고 최후의 반론은 처음부터). */
    @PostMapping("/{id}/retry")
    public GameView retry(@PathVariable String id) {
        return games.act(id, g -> g.retry());
    }

    /** 실패한 판의 진상을 본다(그 뒤로는 다시 할 수 없다). */
    @PostMapping("/{id}/give-up")
    public GameView giveUp(@PathVariable String id) {
        return games.act(id, g -> g.giveUp());
    }

    /** 최후의 반론에 증거 내밀기(탐정이 쓴 말을 함께. AI가 있으면 지목당한 사람이 그 말에 맞춰 받아친다). */
    @PostMapping("/{id}/rebut")
    public GameView rebut(@PathVariable String id, @RequestBody RebutRequest req) {
        return games.rebut(id, req.evidenceId(), req.message());
    }

    /** 최후의 반론 중 증거 없이 말하기. AI가 지목당한 사람을 연기해 받아친다(판정 없음). */
    @PostMapping("/{id}/accusation/talk")
    public GameView confrontTalk(@PathVariable String id, @RequestBody ConfrontTalkRequest req) {
        return games.confrontTalk(id, req.message());
    }
}

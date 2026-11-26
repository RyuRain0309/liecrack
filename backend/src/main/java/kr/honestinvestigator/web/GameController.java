package kr.honestinvestigator.web;

import kr.honestinvestigator.game.GameService;
import kr.honestinvestigator.game.view.GameView;
import kr.honestinvestigator.scenario.model.Topic;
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

    public GameController(GameService games) {
        this.games = games;
    }

    public record CreateGameRequest(String caseId) {
    }

    public record MoveRequest(String roomId) {
    }

    public record InvestigateRequest(String pointId) {
    }

    public record AskRequest(String npcId, Topic topic) {
    }

    public record ClueRequest(String npcId, String clueId) {
    }

    public record ContradictRequest(String statementId, String evidenceId) {
    }

    public record ChatRequest(String npcId, String message) {
    }

    public record NpcRequest(String npcId) {
    }

    public record AccuseRequest(String culpritNpcId) {
    }

    public record RebutRequest(String evidenceId) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameView create(@RequestBody CreateGameRequest req) {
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

    @PostMapping("/{id}/ask")
    public GameView ask(@PathVariable String id, @RequestBody AskRequest req) {
        return games.act(id, g -> g.ask(req.npcId(), req.topic()));
    }

    @PostMapping("/{id}/ask-about")
    public GameView askAbout(@PathVariable String id, @RequestBody ClueRequest req) {
        return games.act(id, g -> g.askAbout(req.npcId(), req.clueId()));
    }

    @PostMapping("/{id}/analyze")
    public GameView analyze(@PathVariable String id, @RequestBody ClueRequest req) {
        return games.act(id, g -> g.analyze(req.npcId(), req.clueId()));
    }

    @PostMapping("/{id}/contradict")
    public GameView contradict(@PathVariable String id, @RequestBody ContradictRequest req) {
        return games.act(id, g -> g.contradict(req.statementId(), req.evidenceId()));
    }

    /** 승무원에게 조언 구하기(무료). 다음에 볼 방향만 짚는다. */
    @PostMapping("/{id}/advise")
    public GameView advise(@PathVariable String id, @RequestBody NpcRequest req) {
        return games.act(id, g -> g.advise(req.npcId()));
    }

    /** 자유 질문(AI). 키가 없으면 AI_UNAVAILABLE. */
    @PostMapping("/{id}/chat")
    public GameView chat(@PathVariable String id, @RequestBody ChatRequest req) {
        return games.chat(id, req.npcId(), req.message());
    }

    @PostMapping("/{id}/accusation/begin")
    public GameView beginAccusation(@PathVariable String id) {
        return games.act(id, g -> g.beginAccusation());
    }

    @PostMapping("/{id}/accusation/cancel")
    public GameView cancelAccusation(@PathVariable String id) {
        return games.act(id, g -> g.cancelAccusation());
    }

    /** 범인 지목. 맞으면 최후의 반론 대결이 시작되고, 틀리면 실패로 끝난다. */
    @PostMapping("/{id}/accuse")
    public GameView accuse(@PathVariable String id, @RequestBody AccuseRequest req) {
        return games.act(id, g -> g.accuse(req.culpritNpcId()));
    }

    /** 최후의 반론에서 물러나 다시 조사한다(신뢰도 -1). 다시 지목하러 가면 같은 범인의 남은 반론부터. */
    @PostMapping("/{id}/accusation/retreat")
    public GameView retreat(@PathVariable String id) {
        return games.act(id, g -> g.retreat());
    }

    /** 최후의 반론에 증거 내밀기. */
    @PostMapping("/{id}/rebut")
    public GameView rebut(@PathVariable String id, @RequestBody RebutRequest req) {
        return games.act(id, g -> g.rebut(req.evidenceId()));
    }
}

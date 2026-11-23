package kr.honestinvestigator.web;

import java.util.List;
import kr.honestinvestigator.game.GameService;
import kr.honestinvestigator.game.view.GameView;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 1인 핫시트 게임 API. 행동은 항상 "지금 차례인 직업"으로 처리되며, 클라이언트가 직업을 고를 수 없다.
 * 모든 응답은 그 시점의 {@link GameView}.
 */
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

    public record TalkRequest(String npcId) {
    }

    public record ReportRequest(List<String> clueIds) {
    }

    public record AccuseRequest(String culpritNpcId, String motiveId, String methodId) {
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

    @PostMapping("/{id}/talk")
    public GameView talk(@PathVariable String id, @RequestBody TalkRequest req) {
        return games.act(id, g -> g.talk(req.npcId()));
    }

    @PostMapping("/{id}/end-turn")
    public GameView endTurn(@PathVariable String id) {
        return games.act(id, g -> g.endTurn());
    }

    @PostMapping("/{id}/report")
    public GameView report(@PathVariable String id, @RequestBody ReportRequest req) {
        return games.act(id, g -> g.submitReport(req.clueIds()));
    }

    @PostMapping("/{id}/accuse")
    public GameView accuse(@PathVariable String id, @RequestBody AccuseRequest req) {
        return games.act(id, g -> g.accuse(req.culpritNpcId(), req.motiveId(), req.methodId()));
    }
}

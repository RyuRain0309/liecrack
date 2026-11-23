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
 * 혼자 하기 게임 API. 플레이어는 게임을 만들 때 고른 직업으로만 행동하고, 나머지 직업은 서버의 봇이 맡는다.
 * 모든 응답은 그 시점의 {@link GameView}.
 */
@RestController
@RequestMapping("/api/games")
public class GameController {

    private final GameService games;

    public GameController(GameService games) {
        this.games = games;
    }

    public record CreateGameRequest(String caseId, String jobId) {
    }

    public record MoveRequest(String roomId) {
    }

    public record InvestigateRequest(String pointId) {
    }

    public record TalkRequest(String npcId) {
    }

    public record ReportRequest(List<String> clueIds) {
    }

    public record ChallengeRequest(int entryId) {
    }

    public record AccuseRequest(String culpritNpcId, String motiveId, String methodId, String insiderJobId) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameView create(@RequestBody CreateGameRequest req) {
        return games.create(req.caseId(), req.jobId());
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

    @PostMapping("/{id}/challenge")
    public GameView challenge(@PathVariable String id, @RequestBody ChallengeRequest req) {
        return games.act(id, g -> g.challenge(req.entryId()));
    }

    @PostMapping("/{id}/proceed")
    public GameView proceed(@PathVariable String id) {
        return games.act(id, g -> g.proceed());
    }

    @PostMapping("/{id}/accuse")
    public GameView accuse(@PathVariable String id, @RequestBody AccuseRequest req) {
        return games.act(id, g -> g.accuse(req.culpritNpcId(), req.motiveId(), req.methodId(), req.insiderJobId()));
    }
}

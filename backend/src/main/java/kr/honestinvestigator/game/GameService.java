package kr.honestinvestigator.game;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import kr.honestinvestigator.game.view.GameView;
import kr.honestinvestigator.game.view.GameViewMapper;
import kr.honestinvestigator.scenario.ScenarioRegistry;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.model.Job;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 진행 중인 게임을 메모리에 보관한다(서버 재시작 시 사라짐, 만료 없음).
 */
@Service
public class GameService {

    private final ScenarioRegistry scenarios;
    private final int apPerRound;
    private final Map<String, Game> games = new ConcurrentHashMap<>();
    private final GameViewMapper mapper = new GameViewMapper();

    public GameService(ScenarioRegistry scenarios, @Value("${game.ap-per-round:3}") int apPerRound) {
        this.scenarios = scenarios;
        this.apPerRound = apPerRound;
    }

    /** 혼자 하기: 플레이어는 jobId를 맡고, 나머지는 봇. 내부자는 봇 중에서 무작위로 정한다. */
    public GameView create(String caseId, String jobId) {
        CaseFile c = scenarios.cases().get(caseId);
        if (c == null) {
            throw new NotFoundException("없는 사건: " + caseId);
        }
        GameMap map = scenarios.maps().get(c.mapId());
        List<String> bots = map.jobs().stream().map(Job::jobId).filter(j -> !j.equals(jobId)).toList();
        if (bots.size() == map.jobs().size()) {
            throw new GameRuleException(RuleViolation.UNKNOWN_JOB, "이 사건의 수사팀에 없는 직업: " + jobId);
        }
        Random rng = new Random();
        String insider = bots.get(rng.nextInt(bots.size()));
        String id = UUID.randomUUID().toString();
        Game game = new Game(id, c, map, apPerRound, jobId, insider, rng);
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
            return mapper.toView(game);
        }
    }

    private GameView view(Game game) {
        synchronized (game) {
            return mapper.toView(game);
        }
    }

    private Game find(String gameId) {
        Game game = games.get(gameId);
        if (game == null) {
            throw new NotFoundException("없는 게임: " + gameId);
        }
        return game;
    }
}

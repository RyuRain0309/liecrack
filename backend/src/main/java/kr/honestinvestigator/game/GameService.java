package kr.honestinvestigator.game;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import kr.honestinvestigator.game.view.GameView;
import kr.honestinvestigator.game.view.GameViewMapper;
import kr.honestinvestigator.scenario.ScenarioRegistry;
import kr.honestinvestigator.scenario.model.CaseFile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 진행 중인 게임을 메모리에 보관한다(2단계: 서버 재시작 시 사라짐, 만료 없음).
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

    public GameView create(String caseId) {
        CaseFile c = scenarios.cases().get(caseId);
        if (c == null) {
            throw new NotFoundException("없는 사건: " + caseId);
        }
        String id = UUID.randomUUID().toString();
        Game game = new Game(id, c, scenarios.maps().get(c.mapId()), apPerRound);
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

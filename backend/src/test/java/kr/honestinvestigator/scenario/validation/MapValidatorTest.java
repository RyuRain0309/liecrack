package kr.honestinvestigator.scenario.validation;

import static kr.honestinvestigator.scenario.Fixtures.codes;
import static kr.honestinvestigator.scenario.Fixtures.room;
import static kr.honestinvestigator.scenario.Fixtures.strings;
import static kr.honestinvestigator.scenario.Fixtures.tinyMapTree;
import static kr.honestinvestigator.scenario.Fixtures.toMap;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.honestinvestigator.scenario.Fixtures;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class MapValidatorTest {

    private final MapValidator validator = new MapValidator();

    private List<ValidationIssue> validate(ObjectNode tree) {
        return validator.validate(toMap(tree));
    }

    @Test
    void 유효한_맵은_이슈가_없다() {
        assertThat(validator.validate(Fixtures.tinyMap())).isEmpty();
    }

    @Test
    void 직업이_4개_미만이면_오류() {
        ObjectNode tree = tinyMapTree();
        ((ArrayNode) tree.get("jobs")).remove(3);
        assertThat(codes(validate(tree))).contains(IssueCode.MAP_JOB_COUNT);
    }

    @Test
    void 직업이_5개_초과면_오류() {
        ObjectNode tree = tinyMapTree();
        ArrayNode jobs = (ArrayNode) tree.get("jobs");
        jobs.addObject().put("jobId", "job_e").put("name", "E").put("description", "E");
        jobs.addObject().put("jobId", "job_f").put("name", "F").put("description", "F");
        assertThat(codes(validate(tree))).contains(IssueCode.MAP_JOB_COUNT);
    }

    @Test
    void 방_id가_중복되면_오류() {
        ObjectNode tree = tinyMapTree();
        room(tree, "r_end").put("roomId", "r_mid");
        assertThat(codes(validate(tree))).contains(IssueCode.MAP_DUPLICATE_ID);
    }

    @Test
    void 조사_포인트_id는_맵_전체에서_유일해야_한다() {
        ObjectNode tree = tinyMapTree();
        ((ObjectNode) room(tree, "r_end").get("investigationPoints").get(0)).put("pointId", "p_start");
        assertThat(codes(validate(tree))).contains(IssueCode.MAP_DUPLICATE_ID);
    }

    @Test
    void 시작_방이_없으면_오류() {
        ObjectNode tree = tinyMapTree();
        tree.put("startRoomId", "r_nowhere");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.MAP_UNKNOWN_START_ROOM);
    }

    @Test
    void 없는_방과_인접하면_오류() {
        ObjectNode tree = tinyMapTree();
        ((ArrayNode) room(tree, "r_end").get("adjacent")).add("r_nowhere");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.MAP_UNKNOWN_ADJACENT_ROOM);
    }

    @Test
    void 자기_자신과_인접하면_오류() {
        ObjectNode tree = tinyMapTree();
        ((ArrayNode) room(tree, "r_end").get("adjacent")).add("r_end");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.MAP_SELF_ADJACENT);
    }

    @Test
    void 연결은_양방향이어야_한다() {
        ObjectNode tree = tinyMapTree();
        // r_start -> r_end 를 추가했지만 r_end -> r_start 는 없음
        ((ArrayNode) room(tree, "r_start").get("adjacent")).add("r_end");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.MAP_ADJACENCY_NOT_SYMMETRIC);
    }

    @Test
    void 시작_방에서_갈_수_없는_방이_있으면_오류() {
        ObjectNode tree = tinyMapTree();
        ObjectNode island = ((ArrayNode) tree.get("rooms")).addObject();
        island.put("roomId", "r_island").put("name", "섬").put("description", "-");
        island.set("adjacent", strings());
        island.putArray("investigationPoints");
        assertThat(codes(validate(tree))).containsExactly(IssueCode.MAP_ROOM_UNREACHABLE);
    }

    @Test
    void 조사_포인트가_없는_직업을_참조하면_오류() {
        ObjectNode tree = tinyMapTree();
        ((ObjectNode) room(tree, "r_start").get("investigationPoints").get(0))
                .set("jobs", strings("job_a", "job_ghost"));
        assertThat(codes(validate(tree))).contains(IssueCode.MAP_UNKNOWN_JOB);
    }

    @Test
    void 조사할_포인트가_없는_직업은_경고() {
        ObjectNode tree = tinyMapTree();
        // p_end 에서 job_d 를 빼면 job_d 가 조사할 포인트가 없어진다
        ((ObjectNode) room(tree, "r_end").get("investigationPoints").get(0))
                .set("jobs", strings("job_c", "job_a"));
        List<ValidationIssue> issues = validate(tree);
        assertThat(codes(issues)).containsExactly(IssueCode.MAP_JOB_WITHOUT_POINT);
        assertThat(issues.getFirst().severity()).isEqualTo(Severity.WARNING);
    }
}

package kr.honestinvestigator.scenario.validation;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.model.InvestigationPoint;
import kr.honestinvestigator.scenario.model.Job;
import kr.honestinvestigator.scenario.model.Room;

/** 맵 검증: id 중복, 방 연결(대칭/도달 가능), 직업 수, 조사 포인트의 직업 참조. */
public final class MapValidator {

    public List<ValidationIssue> validate(GameMap map) {
        IssueCollector out = new IssueCollector();

        int jobCount = map.jobs().size();
        if (jobCount < GameRules.MIN_PLAYERS || jobCount > GameRules.MAX_PLAYERS) {
            out.add(IssueCode.MAP_JOB_COUNT, "jobs",
                    "직업 수(=인원)는 %d~%d여야 하는데 %d개임"
                            .formatted(GameRules.MIN_PLAYERS, GameRules.MAX_PLAYERS, jobCount));
        }

        Set<String> jobIds = out.uniqueIds(map.jobs(), Job::jobId, IssueCode.MAP_DUPLICATE_ID, "jobs");
        out.uniqueIds(map.rooms(), Room::roomId, IssueCode.MAP_DUPLICATE_ID, "rooms");
        List<InvestigationPoint> allPoints = map.rooms().stream()
                .flatMap(r -> r.investigationPoints().stream())
                .toList();
        out.uniqueIds(allPoints, InvestigationPoint::pointId, IssueCode.MAP_DUPLICATE_ID, "rooms[].investigationPoints");

        Map<String, Room> rooms = new HashMap<>();
        map.rooms().forEach(r -> rooms.putIfAbsent(r.roomId(), r));

        checkAdjacency(map, rooms, out);
        checkReachability(map, rooms, out);
        checkPointJobs(map, jobIds, out);

        return out.issues();
    }

    private void checkAdjacency(GameMap map, Map<String, Room> rooms, IssueCollector out) {
        for (Room room : map.rooms()) {
            String path = "rooms[%s].adjacent".formatted(room.roomId());
            for (String next : room.adjacent()) {
                if (next.equals(room.roomId())) {
                    out.add(IssueCode.MAP_SELF_ADJACENT, path, "자기 자신과 인접할 수 없음");
                } else if (!rooms.containsKey(next)) {
                    out.add(IssueCode.MAP_UNKNOWN_ADJACENT_ROOM, path, "없는 방 '%s'".formatted(next));
                } else if (!rooms.get(next).adjacent().contains(room.roomId())) {
                    out.add(IssueCode.MAP_ADJACENCY_NOT_SYMMETRIC, path,
                            "'%s'→'%s' 연결은 있지만 반대 방향이 없음".formatted(room.roomId(), next));
                }
            }
        }
    }

    private void checkReachability(GameMap map, Map<String, Room> rooms, IssueCollector out) {
        if (!rooms.containsKey(map.startRoomId())) {
            out.add(IssueCode.MAP_UNKNOWN_START_ROOM, "startRoomId", "없는 방 '%s'".formatted(map.startRoomId()));
            return;
        }
        Set<String> visited = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(map.startRoomId());
        visited.add(map.startRoomId());
        while (!queue.isEmpty()) {
            for (String next : rooms.get(queue.poll()).adjacent()) {
                if (rooms.containsKey(next) && visited.add(next)) {
                    queue.add(next);
                }
            }
        }
        for (Room room : map.rooms()) {
            if (!visited.contains(room.roomId())) {
                out.add(IssueCode.MAP_ROOM_UNREACHABLE, "rooms[%s]".formatted(room.roomId()),
                        "시작 방 '%s'에서 갈 수 없음".formatted(map.startRoomId()));
            }
        }
    }

    private void checkPointJobs(GameMap map, Set<String> jobIds, IssueCollector out) {
        Set<String> jobsWithPoint = new HashSet<>();
        for (Room room : map.rooms()) {
            for (InvestigationPoint point : room.investigationPoints()) {
                for (String jobId : point.jobs()) {
                    if (jobIds.contains(jobId)) {
                        jobsWithPoint.add(jobId);
                    } else {
                        out.add(IssueCode.MAP_UNKNOWN_JOB,
                                "rooms[%s].investigationPoints[%s].jobs".formatted(room.roomId(), point.pointId()),
                                "없는 직업 '%s'".formatted(jobId));
                    }
                }
            }
        }
        for (Job job : map.jobs()) {
            if (!jobsWithPoint.contains(job.jobId())) {
                out.add(IssueCode.MAP_JOB_WITHOUT_POINT, "jobs[%s]".formatted(job.jobId()),
                        "이 직업이 조사할 수 있는 포인트가 없음(NPC 대화로만 단서를 얻음)");
            }
        }
    }
}

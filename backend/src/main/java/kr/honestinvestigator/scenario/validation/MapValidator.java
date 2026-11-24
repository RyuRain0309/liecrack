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
import kr.honestinvestigator.scenario.model.Investigator;
import kr.honestinvestigator.scenario.model.Room;

/** 맵 검증: id 중복, 방 연결(대칭/도달 가능), 수사관 위치, 평면도 배치. */
public final class MapValidator {

    public List<ValidationIssue> validate(GameMap map) {
        IssueCollector out = new IssueCollector();

        out.uniqueIds(map.rooms(), Room::roomId, IssueCode.MAP_DUPLICATE_ID, "rooms");
        List<InvestigationPoint> allPoints = map.rooms().stream()
                .flatMap(r -> r.investigationPoints().stream())
                .toList();
        out.uniqueIds(allPoints, InvestigationPoint::pointId, IssueCode.MAP_DUPLICATE_ID, "rooms[].investigationPoints");
        out.uniqueIds(map.investigators(), Investigator::npcId, IssueCode.MAP_DUPLICATE_ID, "investigators");

        Map<String, Room> rooms = new HashMap<>();
        map.rooms().forEach(r -> rooms.putIfAbsent(r.roomId(), r));

        checkAdjacency(map, rooms, out);
        checkReachability(map, rooms, out);
        checkInvestigators(map, rooms, out);
        checkLayout(map, rooms, out);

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

    private void checkInvestigators(GameMap map, Map<String, Room> rooms, IssueCollector out) {
        for (Investigator inv : map.investigators()) {
            if (!rooms.containsKey(inv.roomId())) {
                out.add(IssueCode.MAP_UNKNOWN_ROOM, "investigators[%s].roomId".formatted(inv.npcId()),
                        "없는 방 '%s'".formatted(inv.roomId()));
            }
        }
    }

    /** 평면도: 방끼리 겹치면 오류, 인접한 방이 맞닿아 있지 않으면 경고(지도가 실제 연결과 다르게 보임). */
    private void checkLayout(GameMap map, Map<String, Room> rooms, IssueCollector out) {
        List<Room> list = map.rooms().stream().filter(r -> r.layout() != null).toList();
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Room a = list.get(i);
                Room b = list.get(j);
                if (a.layout().overlaps(b.layout())) {
                    out.add(IssueCode.MAP_LAYOUT_OVERLAP, "rooms[%s].layout".formatted(b.roomId()),
                            "'%s' 방과 겹침".formatted(a.roomId()));
                }
            }
        }
        Set<String> reported = new HashSet<>();
        for (Room room : list) {
            for (String next : room.adjacent()) {
                Room other = rooms.get(next);
                if (other == null || other.layout() == null || next.equals(room.roomId())) {
                    continue;
                }
                String pair = room.roomId().compareTo(next) < 0 ? room.roomId() + "|" + next : next + "|" + room.roomId();
                if (!room.layout().touches(other.layout()) && reported.add(pair)) {
                    out.add(IssueCode.MAP_ADJACENT_ROOMS_APART, "rooms[%s].layout".formatted(room.roomId()),
                            "인접한 '%s' 방과 평면도에서 맞닿지 않음".formatted(next));
                }
            }
        }
    }
}

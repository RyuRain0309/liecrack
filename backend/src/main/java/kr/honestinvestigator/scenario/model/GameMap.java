package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 맵(무대). 여러 사건이 재사용한다. 방과 조사 지점, 플레이어(탐정), 배에 상주하는 동료 수사관을 정의한다.
 */
public record GameMap(
        String mapId,
        String name,
        String description,
        String startRoomId,
        Detective detective,
        List<Investigator> investigators,
        List<Room> rooms) {

    public GameMap {
        investigators = Lists.orEmpty(investigators);
        rooms = Lists.orEmpty(rooms);
    }

    /** 평면도 격자 가로 칸 수. */
    public int cols() {
        return rooms.stream().filter(r -> r.layout() != null).mapToInt(r -> r.layout().right()).max().orElse(0);
    }

    /** 평면도 격자 세로 칸 수. */
    public int rows() {
        return rooms.stream().filter(r -> r.layout() != null).mapToInt(r -> r.layout().bottom()).max().orElse(0);
    }
}

package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 맵(무대). 여러 사건이 재사용한다. 수사팀 직업도 맵이 정의하며, 플레이 인원 = 직업 수.
 */
public record GameMap(
        String mapId,
        String name,
        String description,
        String startRoomId,
        List<Job> jobs,
        List<Room> rooms) {

    public GameMap {
        jobs = Lists.orEmpty(jobs);
        rooms = Lists.orEmpty(rooms);
    }

    public int playerCount() {
        return jobs.size();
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

package kr.honestinvestigator.scenario.model;

import java.util.List;

public record Room(
        String roomId,
        String name,
        String description,
        List<String> adjacent,
        List<InvestigationPoint> investigationPoints,
        Layout layout) {

    public Room {
        adjacent = Lists.orEmpty(adjacent);
        investigationPoints = Lists.orEmpty(investigationPoints);
    }
}

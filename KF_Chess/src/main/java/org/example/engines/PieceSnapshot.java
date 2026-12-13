package org.example.engines;

import org.example.models.Position;
import org.example.models.State;

public record PieceSnapshot(
        int id,
        char type,
        char color,
        Position position,
        Position targetPosition,
        State state
) {
    public String toAssetKey() {
        return color + "_" + Character.toUpperCase(type);
    }
}
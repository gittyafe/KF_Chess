package org.example.engines;

import java.util.List;

public record GameSnapshot(
        List<PieceSnapshot> pieces,
        boolean isGameOver
) {}
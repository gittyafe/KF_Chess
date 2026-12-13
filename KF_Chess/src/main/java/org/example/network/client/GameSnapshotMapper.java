package org.example.network.client;

import static org.example.network.client.JsonFields.asList;
import static org.example.network.client.JsonFields.asMap;
import static org.example.network.client.JsonFields.charValue;
import static org.example.network.client.JsonFields.intValue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.example.engines.GameSnapshot;
import org.example.engines.PieceSnapshot;
import org.example.models.Position;
import org.example.models.State;

public final class GameSnapshotMapper {

    private GameSnapshotMapper() {}

    public static GameSnapshot fromMap(Map<String, Object> snapshotMap) {
        List<PieceSnapshot> pieces = new ArrayList<>();
        List<Object> piecesList = asList(snapshotMap.get("pieces"));

        if (piecesList != null) {
            for (Object item : piecesList) {
                pieces.add(pieceFromMap(asMap(item)));
            }
        }

        return new GameSnapshot(pieces, readGameOverFlag(snapshotMap));
    }

    private static PieceSnapshot pieceFromMap(Map<String, Object> pieceMap) {
        int id = intValue(pieceMap.get("id"));
        char type = charValue(pieceMap.get("type"));
        char color = charValue(pieceMap.get("color"));

        Position position = positionFromMap(asMap(pieceMap.get("position")));
        Position targetPosition = positionFromMap(asMap(pieceMap.get("targetPosition")));
        State state = State.valueOf((String) pieceMap.get("state"));

        return new PieceSnapshot(id, type, color, position, targetPosition, state);
    }

    private static Position positionFromMap(Map<String, Object> posMap) {
        int row = intValue(posMap.get("row"));
        int col = intValue(posMap.get("column"));
        return new Position(row, col);
    }

    /** Older servers send this flag as "isGameOver". */
    private static boolean readGameOverFlag(Map<String, Object> snapshotMap) {
        Object flag = snapshotMap.get("isGameOver");
        if (flag == null) {
            flag = snapshotMap.get("gameOver");
        }
        return flag instanceof Boolean isGameOver && isGameOver;
    }
}

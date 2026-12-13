package org.example.engines;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class GameHistoryManager implements MoveListener {
    private final List<MoveEntry> whiteMoves = new ArrayList<>();
    private final List<MoveEntry> blackMoves = new ArrayList<>();

    @Override
    public void onMoveAdded(String time, String move, char color) {
        MoveEntry entry = new MoveEntry(time, move);
        if (Character.toLowerCase(color) == 'w') {
            whiteMoves.add(entry);
        } else {
            blackMoves.add(entry);
        }
    }

    public List<MoveEntry> getWhiteMoves() {
        return Collections.unmodifiableList(whiteMoves);
    }

    public List<MoveEntry> getBlackMoves() {
        return Collections.unmodifiableList(blackMoves);
    }
}

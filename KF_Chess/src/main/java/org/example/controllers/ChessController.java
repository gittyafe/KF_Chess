package org.example.controllers;

import org.example.engines.GameSnapshot;

public interface ChessController {

    void click(int col, int row);

    void jump(int col, int row);

    void clearSelection();

    default void updateSnapshot(GameSnapshot snapshot) {
    }
}
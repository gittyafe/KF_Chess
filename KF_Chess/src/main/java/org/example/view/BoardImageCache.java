package org.example.view;

import java.awt.Dimension;

public class BoardImageCache {
    private final String boardImagePath;

    private Img cachedBaseBoard;
    private int cachedSize = -1;

    public BoardImageCache(String boardImagePath) {
        this.boardImagePath = boardImagePath;
    }

    public Img isolatedCopy(int size) {
        if (cachedBaseBoard == null || cachedSize != size) {
            cachedBaseBoard = new Img().read(boardImagePath, new Dimension(size, size), false, null);
            cachedSize = size;
        }
        return cachedBaseBoard.copy();
    }
}

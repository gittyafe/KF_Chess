package org.example.view;

public class BoardImageCache {
    private final int rows;
    private final int cols;

    private Img cachedBaseBoard;
    private int cachedSize = -1;

    public BoardImageCache(int rows, int cols) {
        this.rows = rows;
        this.cols = cols;
    }

    public Img isolatedCopy(int size) {
        if (cachedBaseBoard == null || cachedSize != size) {
            cachedBaseBoard = BoardStyle.paintSquares(size, rows, cols);
            cachedSize = size;
        }
        return cachedBaseBoard.copy();
    }
}

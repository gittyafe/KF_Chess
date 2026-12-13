package org.example.view;

import static org.example.view.LayoutConstants.*;

public class BoardLayoutCalculator {

    public record Metrics(
            int windowWidth,
            int windowHeight,
            int boardX,
            int boardY,
            int boardSize,
            int panelWidth,
            int leftPanelX,
            int rightPanelX,
            double scale
    ) {}

    public Metrics calculate(int rawWindowWidth, int rawWindowHeight) {
        return calculate(rawWindowWidth, rawWindowHeight, 1.0);
    }

    /** Sizes are in device pixels; {@code scale} is device pixels per logical pixel. */
    public Metrics calculate(int rawWindowWidth, int rawWindowHeight, double scale) {
        if (!(scale > 0)) scale = 1.0;
        int width = Math.max(px(MIN_WINDOW_WIDTH_PX, scale), rawWindowWidth);
        int height = Math.max(px(MIN_WINDOW_HEIGHT_PX, scale), rawWindowHeight);

        int boardSize = (int) Math.min(width * BOARD_WIDTH_TO_WINDOW_RATIO, height - px(VERTICAL_CHROME_PX, scale));
        boardSize = Math.max(px(MIN_BOARD_SIZE_PX, scale), boardSize);

        int boardY = (height - boardSize) / 2;
        int boardX = (width - boardSize) / 2;

        int panelWidth = Math.min(px(MAX_PANEL_WIDTH_PX, scale), (int) (width * PANEL_WIDTH_TO_WINDOW_RATIO));

        int leftPanelX = (boardX - panelWidth) / 2;
        int rightPanelX = boardX + boardSize + leftPanelX;

        return new Metrics(width, height, boardX, boardY, boardSize, panelWidth, leftPanelX, rightPanelX, scale);
    }

    private static int px(int logical, double scale) {
        return (int) Math.round(logical * scale);
    }
}

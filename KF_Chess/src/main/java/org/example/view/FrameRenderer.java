package org.example.view;

import java.util.List;

import org.example.engines.MoveEntry;

import static org.example.view.LayoutConstants.*;

public class FrameRenderer {
    private final BoardGeometry geometry;

    public FrameRenderer(BoardGeometry geometry) {
        this.geometry = geometry;
    }

    public void drawBackground(Img frame, int width, int height) {
        frame.fillRect(0, 0, width, height, BACKGROUND_COLOR);
    }

    public void drawBoardFrame(Img frame, BoardLayoutCalculator.Metrics layout) {
        BoardStyle.paintFrame(frame, layout.boardX(), layout.boardY(), layout.boardSize(),
                geometry.getRows(), geometry.getCols(), layout.scale());
    }

    public void drawPlayerPanel(Img frame, String playerName, boolean white, boolean you,
                                List<Img> capturedIcons, List<MoveEntry> moves, int x, BoardLayoutCalculator.Metrics layout) {
        int cell = geometry.getCellSize();
        int frameThickness = BoardStyle.frameThickness(cell, layout.scale());
        int top = layout.boardY() - frameThickness;
        int height = cell * geometry.getRows() + 2 * frameThickness;
        PlayerPanelStyle.paint(frame, playerName, white, you, capturedIcons, moves, x, top, layout.panelWidth(), height,
                layout.scale());
    }
}

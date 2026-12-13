package org.example.view;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

public final class BoardStyle {
    private BoardStyle() {}

    static final Color LIGHT_SQUARE = new Color(238, 220, 190);
    static final Color DARK_SQUARE = new Color(176, 136, 101);

    static final Color FRAME = new Color(74, 52, 38);
    static final Color FRAME_HIGHLIGHT = new Color(110, 80, 58);
    static final Color FRAME_INNER_EDGE = new Color(40, 27, 19);
    static final Color COORDINATE_TEXT = new Color(234, 214, 186);

    static final Color MOVE_TARGET = new Color(255, 214, 92, 110);
    static final Color JUMP = new Color(110, 170, 255, 95);
    static final Color SHORT_REST = new Color(255, 170, 60, 70);
    static final Color LONG_REST = new Color(200, 60, 50, 80);

    private static final int MAX_FRAME_THICKNESS_PX = 24;
    private static final int MIN_FRAME_THICKNESS_PX = 14;
    private static final int FRAME_CORNER_RADIUS_PX = 14;
    private static final int SHADOW_LAYERS = 8;
    private static final int SHADOW_OFFSET_Y_PX = 5;

    public static Img paintSquares(int boardSize, int rows, int cols) {
        Img board = new Img().createEmpty(boardSize, boardSize, true);
        int cell = boardSize / cols;
        Graphics2D g = board.get().createGraphics();
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                g.setColor((row + col) % 2 == 0 ? LIGHT_SQUARE : DARK_SQUARE);
                g.fillRect(col * cell, row * cell, cell, cell);
            }
        }
        g.dispose();
        return board;
    }

    public static void fillSquare(Img board, int row, int col, int cellSize, Color color) {
        Graphics2D g = board.get().createGraphics();
        g.setComposite(AlphaComposite.SrcOver);
        g.setColor(color);
        g.fillRect(col * cellSize, row * cellSize, cellSize, cellSize);
        g.dispose();
    }

    public static void paintFrame(Img frame, int boardX, int boardY, int boardSize, int rows, int cols, double scale) {
        BufferedImage target = frame.get();
        Graphics2D g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int cell = boardSize / cols;
        int grid = cell * cols;
        int t = frameThickness(cell, scale);
        double radius = FRAME_CORNER_RADIUS_PX * scale;
        double x = boardX - t;
        double y = boardY - t;
        double size = grid + 2.0 * t;

        for (int i = SHADOW_LAYERS; i >= 1; i--) {
            double spread = i * scale;
            g.setColor(new Color(0, 0, 0, 10));
            g.fill(new RoundRectangle2D.Double(x - spread, y - spread + SHADOW_OFFSET_Y_PX * scale,
                    size + 2 * spread, size + 2 * spread, radius + spread, radius + spread));
        }

        g.setColor(FRAME);
        g.fill(new RoundRectangle2D.Double(x, y, size, size, radius, radius));
        g.setColor(FRAME_HIGHLIGHT);
        g.setStroke(new BasicStroke((float) (1.5 * scale)));
        g.draw(new RoundRectangle2D.Double(x + scale, y + scale, size - 2 * scale, size - 2 * scale, radius, radius));

        g.setColor(FRAME_INNER_EDGE);
        g.setStroke(new BasicStroke((float) (2 * scale)));
        g.drawRect(boardX - 1, boardY - 1, grid + 1, grid + 1);

        paintCoordinates(g, boardX, boardY, cell, rows, cols, scale);
        g.dispose();
    }

    static int frameThickness(int cell, double scale) {
        int logicalCell = (int) (cell / scale);
        int logical = Math.max(MIN_FRAME_THICKNESS_PX, Math.min(MAX_FRAME_THICKNESS_PX, logicalCell * 2 / 5));
        return (int) Math.round(logical * scale);
    }

    private static void paintCoordinates(Graphics2D g, int boardX, int boardY, int cell, int rows, int cols, double scale) {
        int logicalSize = Math.max(10, Math.min(14, (int) (cell / scale) / 5));
        g.setFont(new Font("Segoe UI", Font.BOLD, (int) Math.round(logicalSize * scale)));
        g.setColor(COORDINATE_TEXT);
        FontMetrics fm = g.getFontMetrics();
        int half = frameThickness(cell, scale) / 2;
        int textMiddle = (fm.getAscent() - fm.getDescent()) / 2;
        int gridWidth = cell * cols;
        int gridHeight = cell * rows;

        for (int col = 0; col < cols; col++) {
            String letter = String.valueOf((char) ('a' + col));
            int cx = boardX + col * cell + cell / 2 - fm.stringWidth(letter) / 2;
            g.drawString(letter, cx, boardY - half + textMiddle);
            g.drawString(letter, cx, boardY + gridHeight + half + textMiddle);
        }
        for (int row = 0; row < rows; row++) {
            String number = String.valueOf(row + 1);
            int cy = boardY + row * cell + cell / 2 + textMiddle;
            int w = fm.stringWidth(number);
            g.drawString(number, boardX - half - w / 2, cy);
            g.drawString(number, boardX + gridWidth + half - w / 2, cy);
        }
    }
}

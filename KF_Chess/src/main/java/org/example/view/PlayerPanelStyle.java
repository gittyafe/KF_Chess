package org.example.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

import org.example.engines.MoveEntry;

public final class PlayerPanelStyle {
    private PlayerPanelStyle() {}

    private static final Color CARD = new Color(252, 249, 244);
    private static final Color CARD_BORDER = new Color(214, 200, 180);
    private static final Color HEADER = BoardStyle.FRAME;
    private static final Color HEADER_TEXT = new Color(246, 236, 220);
    private static final Color HEADER_SUBTEXT = BoardStyle.COORDINATE_TEXT;
    private static final Color CAPTURED_BOX = new Color(228, 212, 188);
    private static final Color LABEL = new Color(92, 72, 56);
    private static final Color ROW_STRIPE = new Color(246, 239, 228);
    private static final Color DIVIDER = new Color(228, 216, 198);
    private static final Color MOVE_TEXT = new Color(34, 26, 20);
    private static final Color TIME_TEXT = new Color(104, 88, 74);
    private static final Color GOLD = new Color(212, 168, 64);
    private static final Color GOLD_TEXT = new Color(54, 36, 18);

    private static final String FONT = "Segoe UI";
    private static final String FONT_SEMIBOLD = "Segoe UI Semibold";
    private static final int CORNER_RADIUS_PX = 14;
    private static final int PADDING_PX = 14;
    private static final int HEADER_HEIGHT_PX = 58;
    private static final int CAPTURED_LABEL_HEIGHT_PX = 26;
    private static final int CAPTURED_ROWS = 2;
    private static final int MAX_ICON_PX = 28;
    private static final int ICON_GAP_PX = 4;
    private static final int TABLE_HEADER_HEIGHT_PX = 32;
    private static final int ROW_HEIGHT_PX = 30;
    private static final int SHADOW_LAYERS = 6;

    public static void paint(Img frame, String playerName, boolean white, boolean you, List<Img> capturedIcons, List<MoveEntry> moves,
                             int x, int y, int width, int height, double scale) {
        Graphics2D g = frame.get().createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.scale(scale, scale);
        x = (int) Math.round(x / scale);
        y = (int) Math.round(y / scale);
        width = (int) Math.round(width / scale);
        height = (int) Math.round(height / scale);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        for (int i = SHADOW_LAYERS; i >= 1; i--) {
            g.setColor(new Color(0, 0, 0, 9));
            g.fill(new RoundRectangle2D.Double(x - i, y - i + 4, width + 2 * i, height + 2 * i,
                    CORNER_RADIUS_PX + i, CORNER_RADIUS_PX + i));
        }

        Shape card = new RoundRectangle2D.Double(x, y, width, height, CORNER_RADIUS_PX, CORNER_RADIUS_PX);
        g.setColor(CARD);
        g.fill(card);
        g.clip(card);

        paintHeader(g, playerName, white, you, x, y, width);
        int capturedY = y + HEADER_HEIGHT_PX + PADDING_PX;
        int capturedHeight = paintCaptured(g, capturedIcons, x + PADDING_PX, capturedY, width - 2 * PADDING_PX);
        int tableY = capturedY + capturedHeight + PADDING_PX;
        paintMoves(g, moves, x, tableY, width, y + height - tableY);

        g.setClip(null);
        if (you) {
            g.setColor(GOLD);
            g.setStroke(new BasicStroke(2.5f));
            g.draw(new RoundRectangle2D.Double(x + 1.25, y + 1.25, width - 2.5, height - 2.5, CORNER_RADIUS_PX, CORNER_RADIUS_PX));
        } else {
            g.setColor(CARD_BORDER);
            g.setStroke(new BasicStroke(1f));
            g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, width - 1, height - 1, CORNER_RADIUS_PX, CORNER_RADIUS_PX));
        }
        g.dispose();
    }

    private static void paintHeader(Graphics2D g, String playerName, boolean white, boolean you, int x, int y, int width) {
        g.setColor(HEADER);
        g.fillRect(x, y, width, HEADER_HEIGHT_PX);

        int disc = 22;
        int discX = x + PADDING_PX;
        int discY = y + (HEADER_HEIGHT_PX - disc) / 2;
        g.setColor(white ? new Color(250, 246, 238) : new Color(28, 22, 18));
        g.fill(new Ellipse2D.Double(discX, discY, disc, disc));
        g.setColor(white ? new Color(190, 170, 145) : new Color(120, 96, 76));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new Ellipse2D.Double(discX, discY, disc, disc));

        int textX = discX + disc + 10;
        g.setFont(new Font(FONT, Font.BOLD, 17));
        g.setColor(HEADER_TEXT);
        g.drawString(playerName, textX, y + 26);
        g.setFont(new Font(FONT, Font.PLAIN, 14));
        g.setColor(HEADER_SUBTEXT);
        g.drawString(white ? "White" : "Black", textX, y + 45);

        if (you) paintYouTag(g, x + width - PADDING_PX, y + HEADER_HEIGHT_PX / 2);
    }

    private static void paintYouTag(Graphics2D g, int right, int centerY) {
        g.setFont(new Font(FONT, Font.BOLD, 12));
        FontMetrics fm = g.getFontMetrics();
        String text = "YOU";
        int w = fm.stringWidth(text) + 16;
        int h = 20;
        g.setColor(GOLD);
        g.fill(new RoundRectangle2D.Double(right - w, centerY - h / 2.0, w, h, h, h));
        g.setColor(GOLD_TEXT);
        g.drawString(text, right - w + 8, centerY + (fm.getAscent() - fm.getDescent()) / 2);
    }

    private static int paintCaptured(Graphics2D g, List<Img> icons, int x, int y, int width) {
        int perRow = 8;
        int iconSize = Math.min(MAX_ICON_PX, (width - 20) / perRow - ICON_GAP_PX);
        int step = iconSize + ICON_GAP_PX;
        int height = CAPTURED_LABEL_HEIGHT_PX + CAPTURED_ROWS * step + 8;

        g.setColor(CAPTURED_BOX);
        g.fill(new RoundRectangle2D.Double(x, y, width, height, 10, 10));

        g.setFont(new Font(FONT_SEMIBOLD, Font.PLAIN, 14));
        g.setColor(LABEL);
        g.drawString("Captured", x + 10, y + 19);

        int iconsTop = y + CAPTURED_LABEL_HEIGHT_PX;
        if (icons.isEmpty()) {
            g.setFont(new Font(FONT, Font.PLAIN, 13));
            g.setColor(TIME_TEXT);
            drawCentered(g, "Nothing yet", x + width / 2, iconsTop + step);
            return height;
        }

        int shown = Math.min(icons.size(), perRow * CAPTURED_ROWS);
        for (int i = 0; i < shown; i++) {
            int iconX = x + 10 + (i % perRow) * step;
            int iconY = iconsTop + (i / perRow) * step;
            g.drawImage(icons.get(i).get(), iconX, iconY, iconSize, iconSize, null);
        }
        return height;
    }

    private static void paintMoves(Graphics2D g, List<MoveEntry> moves, int x, int y, int width, int height) {
        int timeX = x + PADDING_PX;
        int moveX = x + width / 2 + 4;

        g.setFont(new Font(FONT_SEMIBOLD, Font.PLAIN, 14));
        g.setColor(LABEL);
        g.drawString("Time", timeX, y + 21);
        g.drawString("Move", moveX, y + 21);
        g.setColor(DIVIDER);
        g.fillRect(x + PADDING_PX, y + TABLE_HEADER_HEIGHT_PX - 1, width - 2 * PADDING_PX, 1);

        int rowsTop = y + TABLE_HEADER_HEIGHT_PX;
        int maxRows = Math.max(0, (height - TABLE_HEADER_HEIGHT_PX - PADDING_PX / 2) / ROW_HEIGHT_PX);

        if (moves.isEmpty()) {
            g.setFont(new Font(FONT, Font.PLAIN, 13));
            g.setColor(TIME_TEXT);
            drawCentered(g, "No moves yet", x + width / 2, rowsTop + 24);
            return;
        }

        int first = Math.max(0, moves.size() - maxRows);
        Font timeFont = new Font(FONT, Font.PLAIN, 14);
        Font moveFont = new Font(FONT_SEMIBOLD, Font.PLAIN, 15);
        for (int i = first; i < moves.size(); i++) {
            int rowY = rowsTop + (i - first) * ROW_HEIGHT_PX;
            if ((i - first) % 2 == 1) {
                g.setColor(ROW_STRIPE);
                g.fillRect(x, rowY, width, ROW_HEIGHT_PX);
            }
            MoveEntry move = moves.get(i);
            g.setFont(timeFont);
            g.setColor(TIME_TEXT);
            g.drawString(move.timeString(), timeX, rowY + 20);
            g.setFont(moveFont);
            g.setColor(MOVE_TEXT);
            g.drawString(readableMove(move.moveNotation()), moveX, rowY + 20);
        }
    }

    private static String readableMove(String notation) {
        if (notation != null && notation.matches("[a-h][1-8][a-h][1-8]")) {
            return notation.substring(0, 2) + " \u2192 " + notation.substring(2);
        }
        return notation;
    }

    private static void drawCentered(Graphics2D g, String text, int centerX, int baselineY) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, centerX - fm.stringWidth(text) / 2, baselineY);
    }
}

package org.example.view;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

import org.example.bus.GameEventBus;
import org.example.controllers.NetworkController;
import org.example.models.Role;

public class GameWindow {
    private final JFrame frame;
    private final FrameCanvas canvas;
    private final JLabel statusBoxLabel;
    private final BoardGeometry geometry;

    private final JLabel disconnectLabel;
    private Timer uiCountdownTimer;

    private record BoardOffset(int x, int y) {}
    private volatile BoardOffset boardOffset = new BoardOffset(0, 0);

    private static final double MAX_SCREEN_FRACTION = 0.92;
    private static final Dimension MIN_WINDOW_SIZE = new Dimension(960, 640);

    public GameWindow(String roomName, int initialWidth, int initialHeight, BoardGeometry geometry) {
        this.geometry = geometry;

        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        initialWidth = Math.min(initialWidth, (int) (screen.width * MAX_SCREEN_FRACTION));
        initialHeight = Math.min(initialHeight, (int) (screen.height * MAX_SCREEN_FRACTION));

        frame = new JFrame("KF Chess - Room: " + roomName);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setResizable(true);
        frame.setMinimumSize(new Dimension(Math.min(MIN_WINDOW_SIZE.width, screen.width),
                Math.min(MIN_WINDOW_SIZE.height, screen.height)));
        frame.setLayout(new BorderLayout());

        statusBoxLabel = chip("Watching", new Color(225, 238, 255), new Color(15, 75, 160));
        statusBoxLabel.setVisible(false);

        disconnectLabel = chip("", new Color(255, 235, 235), new Color(200, 40, 55));
        disconnectLabel.setVisible(false);

        canvas = new FrameCanvas();
        canvas.setLayout(new FlowLayout(FlowLayout.CENTER, 10, 4));
        canvas.add(statusBoxLabel);
        canvas.add(disconnectLabel);
        canvas.setPreferredSize(new Dimension(initialWidth, initialHeight));
        frame.add(canvas, BorderLayout.CENTER);

        registerDisconnectListeners();
        registerGameOver();
    }

    public void init(NetworkController controller) {
        updateRole(controller.getRole());

        canvas.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                BoardOffset offset = boardOffset;
                double scale = getScale();
                int pixelX = (int) (e.getX() * scale) - offset.x();
                int pixelY = (int) (e.getY() * scale) - offset.y();

                int col = geometry.columnAt(pixelX);
                int row = geometry.rowAt(pixelY);

                if (SwingUtilities.isLeftMouseButton(e)) {
                    controller.click(col, row);
                } else if (SwingUtilities.isRightMouseButton(e)) {
                    controller.jump(col, row);
                }
            }
        });

        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private void registerDisconnectListeners() {
        GameEventBus.getInstance().subscribe("DISCONNECT_COUNTDOWN", data -> SwingUtilities.invokeLater(() -> {
            if (data instanceof Integer seconds) {
                startUiCountdown(seconds);
            }
        }));

        GameEventBus.getInstance().subscribe("DISCONNECT_CANCELLED", data -> SwingUtilities.invokeLater(this::stopUiCountdown));
    }
    private void registerGameOver(){
        GameEventBus.getInstance().subscribe("GAME_OVER", data -> SwingUtilities.invokeLater(() -> {
            Object[] payload = (Object[]) data;
            String winner = (String) payload[0];
            String reason = payload.length > 1 ? (String) payload[1] : null;

            handleGameOver(winner, reason);
        }));
    }
    private void handleGameOver(String winner, String reason) {
        stopUiCountdown();

        String message;
        if (winner != null && !winner.isBlank()) {
            message = "GAME OVER!\n\nWinner: " + winner;
            if ("RESIGN_DISCONNECT".equals(reason)) {
                message += "\n(Opponent disconnected and timed out)";
            }
        } else {
            message = "GAME OVER!\n\nIt's a Draw!";
        }
        JOptionPane.showMessageDialog(
                frame,
                message,
                "Game Over",
                JOptionPane.INFORMATION_MESSAGE
        );
        frame.dispose();
    }

    private void startUiCountdown(int initialSeconds) {
        if (uiCountdownTimer != null && uiCountdownTimer.isRunning()) {
            uiCountdownTimer.stop();
        }

        final int[] remaining = {initialSeconds};
        disconnectLabel.setText("Opponent disconnected! Resigning in: " + remaining[0] + "s");
        disconnectLabel.setVisible(true);

        uiCountdownTimer = new Timer(1000, e -> {
            remaining[0]--;
            if (remaining[0] > 0) {
                disconnectLabel.setText("Opponent disconnected! Resigning in: " + remaining[0] + "s");
            } else {
                ((Timer) e.getSource()).stop();
                disconnectLabel.setText("Opponent timed out!");
            }
        });
        uiCountdownTimer.start();
    }

    private void stopUiCountdown() {
        if (uiCountdownTimer != null && uiCountdownTimer.isRunning()) {
            uiCountdownTimer.stop();
        }
        disconnectLabel.setText("Opponent reconnected!");
        new Timer(2000, e -> {
            disconnectLabel.setVisible(false);
            ((Timer) e.getSource()).stop();
        }).start();
    }


    public void updateRole(Role role) {
        SwingUtilities.invokeLater(() -> statusBoxLabel.setVisible(role == Role.SPECTATOR));
    }

    private static JLabel chip(String text, Color background, Color foreground) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        label.setOpaque(true);
        label.setBackground(background);
        label.setForeground(foreground);
        label.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(foreground, 1, true),
                new EmptyBorder(1, 10, 1, 10)));
        return label;
    }

    public void onResize(Runnable listener) {
        canvas.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                listener.run();
            }
        });
    }

    public void updateBoardOffsets(int boardX, int boardY) {
        this.boardOffset = new BoardOffset(boardX, boardY);
    }

    /** Device pixels per logical pixel, e.g. 1.25 at 125% Windows display scaling. */
    public double getScale() {
        GraphicsConfiguration config = canvas.getGraphicsConfiguration();
        if (config == null) {
            config = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        }
        return config.getDefaultTransform().getScaleX();
    }

    public int getWidth() { return (int) Math.round(canvas.getWidth() * getScale()); }
    public int getHeight() { return (int) Math.round(canvas.getHeight() * getScale()); }

    public void updateFrame(Img currentFrame) {
        SwingUtilities.invokeLater(() -> canvas.setFrame(currentFrame.get()));
    }

    /** Paints frames rendered at device resolution one-to-one, so they are not stretched by display scaling. */
    private static final class FrameCanvas extends JComponent {
        private BufferedImage frame;

        void setFrame(BufferedImage frame) {
            this.frame = frame;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (frame == null) {
                graphics.setColor(LayoutConstants.BACKGROUND_COLOR);
                graphics.fillRect(0, 0, getWidth(), getHeight());
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            AffineTransform t = g.getTransform();
            g.setTransform(new AffineTransform(1, 0, 0, 1, Math.round(t.getTranslateX()), Math.round(t.getTranslateY())));
            g.drawImage(frame, 0, 0, null);
            g.dispose();
        }
    }
}
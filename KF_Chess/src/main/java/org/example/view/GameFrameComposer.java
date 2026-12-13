package org.example.view;

import org.example.bus.GameEventBus;
import org.example.bus.GameServerEvents;
import org.example.engines.GameHistoryManager;
import org.example.engines.GameSnapshot;
import org.example.models.Role;

import javax.swing.Timer;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public class GameFrameComposer {
    private static final int RENDER_FPS = 30;
    private static final int RENDER_INTERVAL_MS = 1000 / RENDER_FPS;

    private final ImgRenderer boardRenderer;
    private final GameHistoryManager historyManager;
    private final BoardGeometry geometry;
    private final ScoreManager scoreManager;

    private final BoardLayoutCalculator layoutCalculator = new BoardLayoutCalculator();
    private final FrameRenderer frameRenderer;

    private volatile BoardLayoutCalculator.Metrics lastLayout;

    private volatile GameSnapshot lastSnapshot;
    private volatile int lastWindowWidth;
    private volatile int lastWindowHeight;
    private volatile double lastScale = 1.0;

    private final Timer renderTimer;

    private final String username1;
    private final String username2;
    private final Role viewerRole;

    private final Consumer<Object> onBoardUpdate;
    private final Consumer<Object> onPieceCaptured;
    private final Consumer<Object> onMoveLogged;
    private final Consumer<Object> onGameOver;

    public GameFrameComposer(ImgRenderer boardRenderer, GameHistoryManager historyManager,
                             BoardGeometry geometry, ScoreManager scoreManager, String username1, String username2,
                             Role viewerRole) {
        this.boardRenderer = boardRenderer;
        this.historyManager = historyManager;
        this.geometry = geometry;
        this.scoreManager = scoreManager;
        this.frameRenderer = new FrameRenderer(geometry);
        this.username1 = username1;
        this.username2 = username2;
        this.viewerRole = viewerRole;

        this.onBoardUpdate = data -> {
            BoardUpdatePayload payload = (BoardUpdatePayload) data;
            lastSnapshot = payload.snapshot();
            lastWindowWidth = payload.windowWidth();
            lastWindowHeight = payload.windowHeight();
            lastScale = payload.scale();
        };

        this.onPieceCaptured = data -> {
            Object[] captureData = (Object[]) data;
            char capturedType = (char) captureData[0];
            char capturingColor = (char) captureData[1];
            scoreManager.onPieceCaptured(capturedType, capturingColor);
        };

        this.onMoveLogged = data -> {
            Object[] moveData = (Object[]) data;
            String time = (String) moveData[0];
            String move = (String) moveData[1];
            char color = (char) moveData[2];
            historyManager.onMoveAdded(time, move, color);
        };

        this.onGameOver = data -> shutdown();

        GameEventBus.getInstance().subscribe(GameServerEvents.PIECE_CAPTURED, onPieceCaptured);
        GameEventBus.getInstance().subscribe(GameServerEvents.MOVE_LOGGED, onMoveLogged);
        GameEventBus.getInstance().subscribe(GameServerEvents.GAME_OVER, onGameOver);
        GameEventBus.getInstance().subscribe(GameServerEvents.BOARD_UPDATE, onBoardUpdate);

        this.renderTimer = new Timer(RENDER_INTERVAL_MS, e -> {
            GameSnapshot snapshot = lastSnapshot;
            if (snapshot == null) return;
            Img newFrame = composeFrame(snapshot, lastWindowWidth, lastWindowHeight, lastScale);
            GameEventBus.getInstance().publish(GameServerEvents.FRAME_READY, newFrame);
        });
        this.renderTimer.start();
    }

    public void shutdown() {
        renderTimer.stop();
        GameEventBus.getInstance().unsubscribe(GameServerEvents.PIECE_CAPTURED, onPieceCaptured);
        GameEventBus.getInstance().unsubscribe(GameServerEvents.MOVE_LOGGED, onMoveLogged);
        GameEventBus.getInstance().unsubscribe(GameServerEvents.GAME_OVER, onGameOver);
    }

    /** Window size in device pixels; {@code scale} is device pixels per logical pixel. */
    public record BoardUpdatePayload(GameSnapshot snapshot, int windowWidth, int windowHeight, double scale) {}

    public int getBoardX() { return lastLayout != null ? lastLayout.boardX() : 0; }
    public int getBoardY() { return lastLayout != null ? lastLayout.boardY() : 0; }

    public Img composeFrame(GameSnapshot snapshot, int currentWindowWidth, int currentWindowHeight, double scale) {
        long frameTime = System.currentTimeMillis();
        BoardLayoutCalculator.Metrics layout = layoutCalculator.calculate(currentWindowWidth, currentWindowHeight, scale);
        geometry.updateSize(layout.boardSize());
        this.lastLayout = layout;

        Img masterFrame = new Img().createEmpty(layout.windowWidth(), layout.windowHeight(), true);

        frameRenderer.drawBackground(masterFrame, layout.windowWidth(), layout.windowHeight());
        frameRenderer.drawBoardFrame(masterFrame, layout);

        Img boardImg = boardRenderer.drawGame(snapshot, frameTime);
        boardImg.drawOn(masterFrame, layout.boardX(), layout.boardY());

        frameRenderer.drawPlayerPanel(masterFrame, username2, false, viewerRole == Role.BLACK,
                capturedIcons(scoreManager.getCapturedByBlack(), 'w'),
                historyManager.getBlackMoves(), layout.leftPanelX(), layout);
        frameRenderer.drawPlayerPanel(masterFrame, username1, true, viewerRole == Role.WHITE,
                capturedIcons(scoreManager.getCapturedByWhite(), 'b'),
                historyManager.getWhiteMoves(), layout.rightPanelX(), layout);

        return masterFrame;
    }

    private List<Img> capturedIcons(List<Character> capturedTypes, char capturedColor) {
        return capturedTypes.stream()
                .sorted(Comparator.comparingInt(GameFrameComposer::pieceValue).reversed())
                .map(type -> boardRenderer.pieceIcon(capturedColor, type))
                .filter(Objects::nonNull)
                .toList();
    }

    private static int pieceValue(char type) {
        return switch (Character.toUpperCase(type)) {
            case 'K' -> 100;
            case 'Q' -> 9;
            case 'R' -> 5;
            case 'B', 'N' -> 3;
            case 'P' -> 1;
            default -> 0;
        };
    }
}
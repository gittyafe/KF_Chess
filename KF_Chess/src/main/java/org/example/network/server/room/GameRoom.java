package org.example.network.server.room;

import lombok.extern.slf4j.Slf4j;
import org.example.database.RatingService;
import org.example.engines.BoardLoader;
import org.example.engines.GameEngine;
import org.example.models.Board;
import org.example.models.Position;
import org.example.network.server.game.DisconnectCountdownManager;
import org.example.network.server.game.GameLoopRunner;
import org.example.realtime.RealTimeArbiter;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
public class GameRoom {

    public enum JoinRole { WHITE, BLACK, SPECTATOR }
    public static final String PATH_BOARD_STARTING_POSITION = "/board.csv";

    public record JoinResult(JoinRole role, char color) {
        public static JoinResult of(JoinRole role) {
            char c = switch (role) {
                case WHITE -> 'W';
                case BLACK -> 'B';
                default -> '-';
            };
            return new JoinResult(role, c);
        }
    }

    private final String roomId;
    private final GameEngine gameEngine;
    private final RoomPlayers players = new RoomPlayers();
    private final RoomMessenger messenger;
    private final GameLoopRunner loopRunner;
    private final DisconnectCountdownManager disconnectManager;
    private final RatingService ratingService = new RatingService();

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    // Prevents ending a game twice, e.g. a checkmate racing a disconnect timeout.
    private final AtomicBoolean gameEnded = new AtomicBoolean(false);

    private Runnable onEndedCallback;

    private static final int BOARD_WIDTH = 8;
    private static final int BOARD_HEIGHT = 8;

    public void setOnEnded(Runnable callback) {
        this.onEndedCallback = callback;
    }

    public GameRoom(String roomId) {
        this.roomId = roomId;

        Board board = new Board(BOARD_WIDTH, BOARD_HEIGHT);
        BoardLoader.loadFromClasspath(board, PATH_BOARD_STARTING_POSITION);
        this.gameEngine = new GameEngine(board, new RealTimeArbiter());

        this.messenger = new RoomMessenger(roomId, players, gameEngine);
        this.loopRunner = new GameLoopRunner(scheduler, this::tick);
        this.disconnectManager = new DisconnectCountdownManager(scheduler, messenger,
                (winner, loser) -> endGame(winner, loser, "RESIGN_DISCONNECT"));

        gameEngine.addCaptureListener((capturedType, capturingColor) -> {
            messenger.broadcastEvent("PIECE_CAPTURED", List.of(capturedType, capturingColor));

            if (gameEngine.isGameOver()) {
                boolean whiteCaptured = (capturingColor == 'W' || capturingColor == 'w');
                String winner = whiteCaptured ? players.getWhiteUsername() : players.getBlackUsername();
                String loser = whiteCaptured ? players.getBlackUsername() : players.getWhiteUsername();
                endGame(winner, loser, "CHECKMATE");
            }
        });

        gameEngine.addMoveListener((time, moveNotation, color) ->
                messenger.broadcastEvent("MOVE_LOGGED", List.of(time, moveNotation, color)));
    }

    public String getRoomId() { return roomId; }

    public synchronized JoinResult addPlayer(WebSocketSession session, String username) {
        JoinRole existingSeat = players.seatOf(username);
        if (existingSeat != null) {
            players.reconnect(session, username);
            if (players.isStarted()) {
                messenger.sendGameStateTo(session);
            }
            return JoinResult.of(existingSeat);
        }

        JoinResult result = players.addPlayer(session, username, roomId);

        switch (result.role()) {
            case BLACK -> {
                messenger.broadcastGameStarted();
                startLoop();
            }
            case SPECTATOR -> {
                if (players.isStarted()) {
                    messenger.sendGameStateTo(session);
                }
            }
            default -> { }
        }
        return result;
    }

    private void tick() {
        if (gameEngine.isGameOver() || !players.isRoomActive()) {
            return;
        }
        gameEngine.wait_((int) GameLoopRunner.TICK_MS);
        messenger.broadcastGameStateIfChanged();
    }

    public void startLoop() { loopRunner.start(roomId); }

    public void stopLoop() { loopRunner.stop(roomId); }

    public void shutdown() {
        stopLoop();
        disconnectManager.cancel();
        scheduler.shutdown();
    }

    public void endGame(String winner, String loser, String reason) {
        if (!gameEnded.compareAndSet(false, true)) return;

        log.info("[SERVER OUT] GAME OVER in room [{}]. Winner: {} ({})", roomId, winner, reason);

        if (winner != null && loser != null) {
            ratingService.applyGameResultAsync(players.getWhiteUsername(), players.getBlackUsername(),
                    winner.equals(players.getWhiteUsername()) ? 1.0 : 0.0);
        }

        messenger.broadcastGameOver(winner, reason);

        // Delayed so GameUpdatesNatsSubscriber can still find the room when broadcasting GAME_OVER.
        scheduler.schedule(() -> {
            shutdown();
            if (onEndedCallback != null) {
                try { onEndedCallback.run(); }
                catch (Exception e) { log.error("[SERVER ERROR] Error in room onEnded callback: {}", e.getMessage()); }
            }
        }, 500, TimeUnit.MILLISECONDS);
    }
    public void sendGameStateToAll() { messenger.broadcastGameState(); }

    public void broadcastEvent(String type, List<Object> data) { messenger.broadcastEvent(type, data); }

    public void broadcast(String messageText) { messenger.broadcastRaw(messageText); }

    public synchronized void handlePlayerDisconnect(WebSocketSession session) {
        if (!players.isStarted() || gameEnded.get()) return;

        String winner = players.opponentUsernameFor(session);
        String loser = players.usernameFor(session);
        disconnectManager.startCountdown(winner, loser);
    }

    public synchronized void handleUserDisconnected(String username) {
        if (!players.isStarted() || gameEnded.get()) return;

        boolean isWhite = username.equals(players.getWhiteUsername());
        boolean isBlack = username.equals(players.getBlackUsername());

        if (isWhite || isBlack) {
            String winner = isWhite ? players.getBlackUsername() : players.getWhiteUsername();
            String loser = username;
            log.info("[GAME ROOM] Player [{}] disconnected from room [{}]. Starting disconnect timer.", username, roomId);
            disconnectManager.startCountdown(winner, loser);
        } else {
            log.info("[GAME ROOM] Spectator [{}] disconnected from room [{}]. Ignored.", username, roomId);
        }
    }

    public void cancelDisconnectTimer() { disconnectManager.cancel(); }

    public synchronized boolean reconnectPlayer(WebSocketSession newSession, String username) {
        if (isEnded()) return false;

        boolean rebound = players.reconnect(newSession, username);
        if (!rebound) return false;

        log.info("[SERVER OUT] Player {} reconnected to room [{}]", username, roomId);
        cancelDisconnectTimer();
        messenger.sendGameStateTo(newSession);
        return true;
    }

    public boolean isSpectator(WebSocketSession session) {
        return players.isSpectator(session);
    }

    public void handleIncomingPayload(String rawJson) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode node = mapper.readTree(rawJson);

            String type = node.has("type") ? node.get("type").asText() : "";

            switch (type) {
                case "MOVE_REQUEST" -> {
                    int fromRow = node.get("fromRow").asInt();
                    int fromCol = node.get("fromCol").asInt();
                    int toRow = node.get("toRow").asInt();
                    int toCol = node.get("toCol").asInt();

                    Position from = new Position(fromRow, fromCol);
                    Position to = new Position(toRow, toCol);

                    this.gameEngine.requestMove(from, to);
                }
                case "JUMP_REQUEST" -> {
                    int row = node.get("row").asInt();
                    int col = node.get("col").asInt();

                    Position destination = new Position(row, col);

                    this.gameEngine.jumpRequest(destination);
                }
                case "PLAYER_DISCONNECT" -> {
                    if (node.has("username")) {
                        String username = node.get("username").asText();
                        handleUserDisconnected(username);
                    }
                }
                default -> log.debug("[GAME ROOM] Received unhandled event type: {}", type);
            }
        } catch (Exception e) {
            log.error("[GAME ROOM ERROR] Error parsing NATS payload in room [{}]: {}", roomId, e.getMessage());
        }
    }

    public char getColorForUsername(String username) { return players.getColorForUsername(username); }

    public void removeSession(WebSocketSession session) { players.removeSession(session); }

    public GameEngine getGameEngine() { return gameEngine; }
    public boolean isStarted() { return players.isStarted(); }
    public boolean isEnded() { return gameEnded.get(); }
    public String getWhiteUsername() { return players.getWhiteUsername(); }
    public String getBlackUsername() { return players.getBlackUsername(); }
    public List<WebSocketSession> getSessions() { return players.getSessions(); }
}

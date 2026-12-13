package org.example.network.server.room;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.example.engines.GameEngine;
import org.example.network.nats.NatsBridge;
import org.example.network.protocol.NetworkDTOs.*;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Slf4j
public class RoomMessenger {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String roomId;
    private final RoomPlayers players;
    private final GameEngine gameEngine;

    public RoomMessenger(String roomId, RoomPlayers players, GameEngine gameEngine) {
        this.roomId = roomId;
        this.players = players;
        this.gameEngine = gameEngine;
    }

    public void broadcastGameStarted() {
        sendToAll(new GameStartedResponse(players.getWhiteUsername(), players.getBlackUsername()));
    }

    public void sendGameStateTo(WebSocketSession session) {
        CompletableFuture.runAsync(() -> {
            try {
                sendTo(session, new GameStartedResponse(players.getWhiteUsername(), players.getBlackUsername()));
                Thread.sleep(100);
                sendTo(session, new BoardUpdateResponse(gameEngine.getSnapshot()));
            } catch (Exception e) {
                log.error("[SERVER ERROR] Error sending state to spectator: {}", e.getMessage());
            }
        });
    }

    public void broadcastGameState() {
        sendToAll(new BoardUpdateResponse(gameEngine.getSnapshot()));
    }

    public void broadcastEvent(String type, List<Object> data) {
        sendToAll(new SimpleEventResponse(type, data));
    }

    public void broadcastGameOver(String winner, String reason) {
        try {
            String json = objectMapper.writeValueAsString(new GameOverResponse(winner == null ? "" : winner, reason));
            log.info("[SERVER OUT] Publishing GAME_OVER to room [{}]: {}", roomId, json);
            broadcastRaw(json);
        } catch (Exception e) {
            log.error("[SERVER ERROR] Error broadcasting GAME_OVER: {}", e.getMessage());
        }
    }

    public void broadcastDisconnectCountdown(int seconds, String winnerIfTimeout) {
        sendToAll(new DisconnectCountdownResponse(seconds, winnerIfTimeout));
    }

    public void broadcastDisconnectCancelled() {
        sendToAll(new DisconnectCancelledResponse());
    }

    public void broadcastRaw(String json) {
        if (this.roomId != null) {
            NatsBridge.publish("game.updates." + this.roomId, json);
        } else {
            log.warn("[ROOM MESSENGER WARN] roomId is null, cannot publish to NATS");
        }
    }

    private void sendToAll(Object dto) {
        try {
            broadcastRaw(objectMapper.writeValueAsString(dto));
        } catch (Exception e) {
            log.error("[SERVER ERROR] Error broadcasting message: {}", e.getMessage());
        }
    }

    private void sendTo(WebSocketSession session, Object dto) throws Exception {
        String json = objectMapper.writeValueAsString(dto);

        if (session == null) {
            log.warn("[ROOM MESSENGER WARN] sendTo() called with a null session; message dropped.");
            return;
        }

        if (session.isOpen()) {
            session.sendMessage(new TextMessage(json));
        } else {
            NatsBridge.publish("gateway.outbound." + session.getId(), json);
        }
    }

    private volatile String lastBroadcastedStateJson;

    public void broadcastGameStateIfChanged() {
        try {
            String json = objectMapper.writeValueAsString(new BoardUpdateResponse(gameEngine.getSnapshot()));
            if (json.equals(lastBroadcastedStateJson)) {
                return;
            }
            lastBroadcastedStateJson = json;
            broadcastRaw(json);
        } catch (Exception e) {
            log.error("[SERVER ERROR] Error broadcasting game state: {}", e.getMessage());
        }
    }

    public void broadcastHeartbeat() {
        sendToAll(new SimpleEventResponse("HEARTBEAT", List.of(System.currentTimeMillis())));
    }
}

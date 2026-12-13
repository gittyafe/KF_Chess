package org.example.network.server.connection;

import lombok.extern.slf4j.Slf4j;
import org.example.network.nats.NatsBridge;
import org.example.network.server.room.GameRoom;
import org.example.network.server.room.PlayerInfo;
import org.example.network.server.room.RoomRegistry;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SessionCloseNatsSubscriber {

    private final RoomRegistry roomRegistry;

    public SessionCloseNatsSubscriber(RoomRegistry roomRegistry) {
        this.roomRegistry = roomRegistry;

        NatsBridge.subscribe("gateway.session.closed", (subject, sessionId) -> handleClosed(sessionId));
    }

    private void handleClosed(String sessionId) {
        try {
            PlayerInfo player = roomRegistry.getPlayerBySessionId(sessionId);
            GameRoom room = roomRegistry.getRoomForSessionId(sessionId);

            if (room != null && player != null) {
                room.handleUserDisconnected(player.username());
            }

            NatsWebSocketSessionAdapter virtualSession = new NatsWebSocketSessionAdapter(sessionId);
            roomRegistry.dropSession(virtualSession);

        } catch (Exception e) {
            log.error("[SESSION] Error handling gateway session close for {}: {}", sessionId, e.getMessage(), e);
        }
    }
}
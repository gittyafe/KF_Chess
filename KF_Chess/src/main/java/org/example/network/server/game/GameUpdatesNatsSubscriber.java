package org.example.network.server.game;

import lombok.extern.slf4j.Slf4j;
import org.example.network.nats.NatsBridge;
import org.example.network.server.room.GameRoom;
import org.example.network.server.room.RoomRegistry;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

@Slf4j
@Component
public class GameUpdatesNatsSubscriber {

    private final RoomRegistry roomRegistry;

    public GameUpdatesNatsSubscriber(RoomRegistry roomRegistry) {
        this.roomRegistry = roomRegistry;

        NatsBridge.subscribe("game.updates.*", (subject, payload) -> {
            String roomId = extractRoomId(subject);
            log.info("[GAME UPDATES] NATS message received on subject {} for room {}. Payload length={}", subject, roomId, payload == null ? 0 : payload.length());
            handleUpdate(roomId, payload);
        });
    }

    private void handleUpdate(String roomId, String payload) {
        GameRoom room = roomRegistry.getRoom(roomId);
        if (room == null) {
            // The room is hosted by another shard, which handles the same broadcast.
            return;
        }

        for (WebSocketSession session : room.getSessions()) {
            try {
                NatsBridge.publish("gateway.outbound." + session.getId(), payload);
            } catch (Exception e) {
                log.error("[GAME UPDATES] Failed to forward update for room {} to session {}: {}",
                        roomId, session.getId(), e.getMessage(), e);
            }
        }
    }

    private String extractRoomId(String subject) {
        return subject.substring(subject.lastIndexOf('.') + 1);
    }
}
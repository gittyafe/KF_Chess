package org.example.network.server.game;

import lombok.extern.slf4j.Slf4j;
import org.example.network.nats.NatsBridge;
import org.example.network.server.room.GameRoom;
import org.example.network.server.room.PlayerInfo;
import org.example.network.server.room.RoomRegistry;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class GameCommandNatsSubscriber {

    private final RoomRegistry roomRegistry;
    private final GameCommandHandler gameCommandHandler;

    public GameCommandNatsSubscriber(RoomRegistry roomRegistry) {
        this.roomRegistry = roomRegistry;
        this.gameCommandHandler = new GameCommandHandler();

        NatsBridge.subscribe("game.commands.*", (subject, payload) -> {
            String sessionId = extractSessionId(subject);
            handleCommand(sessionId, payload);
        });
    }

    private void handleCommand(String sessionId, String payload) {
        GameRoom room = roomRegistry.getRoomForSessionId(sessionId);
        if (room == null) {
            // The room is hosted by another shard, which handles the same broadcast.
            return;
        }

        PlayerInfo player = roomRegistry.getPlayerBySessionId(sessionId);
        if (player == null || !room.isStarted()) {
            return;
        }

        try {
            gameCommandHandler.handle(room, player, payload);
        } catch (Exception e) {
            log.error("[GAME COMMAND] Failed to handle command for session {} in room {}: {}",
                    sessionId, room.getRoomId(), e.getMessage(), e);
        }
    }

    private String extractSessionId(String subject) {
        return subject.substring(subject.lastIndexOf('.') + 1);
    }
}

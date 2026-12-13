package org.example.network.server.game;

import lombok.extern.slf4j.Slf4j;
import org.example.network.nats.NatsBridge;
import org.example.network.server.room.GameRoom;
import org.example.network.server.room.RoomRegistry;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class NatsGameListener {

    private final RoomRegistry roomRegistry;

    public NatsGameListener(RoomRegistry roomRegistry) {
        this.roomRegistry = roomRegistry;

        NatsBridge.subscribe("game.events.*", (subject, rawJson) -> {
            String roomId = extractRoomIdFromSubject(subject);
            GameRoom localRoom = roomRegistry.getRoom(roomId);

            if (localRoom != null) {
                localRoom.handleIncomingPayload(rawJson);
            }
        });
    }

    private static String extractRoomIdFromSubject(String subject) {
        return subject.substring(subject.lastIndexOf('.') + 1);
    }
}

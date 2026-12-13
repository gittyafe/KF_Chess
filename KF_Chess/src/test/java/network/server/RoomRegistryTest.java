package network.server;

import org.example.network.server.connection.NatsWebSocketSessionAdapter;
import org.example.network.server.room.GameRoom;
import org.example.network.server.room.RoomRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.WebSocketSession;

import java.util.ArrayList;
import java.util.List;

import static network.server.ServerTestSupport.awaitTrue;
import static network.server.ServerTestSupport.session;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Uses real GameRooms (built from board.csv). Redis is stubbed as
 * unreachable, which RoomRegistry treats as "this is the only shard" --
 * so these tests cover the local, in-process bookkeeping.
 */
class RoomRegistryTest {

    private ServerTestSupport.StubbedInfrastructure infra;
    private RoomRegistry registry;
    private final List<GameRoom> createdRooms = new ArrayList<>();

    @BeforeEach
    void setUp() {
        infra = new ServerTestSupport.StubbedInfrastructure();
        registry = new RoomRegistry();
    }

    @AfterEach
    void tearDown() {
        createdRooms.forEach(GameRoom::shutdown);
        infra.close();
    }

    private GameRoom createRoom(String roomId) {
        GameRoom room = registry.tryCreateRoom(roomId);
        assertNotNull(room, "room " + roomId + " should have been created");
        createdRooms.add(room);
        return room;
    }

    @Test
    void tryCreateRoom_succeedsOnce_thenReturnsNullForDuplicateId() {
        GameRoom first = createRoom("room1");

        assertNull(registry.tryCreateRoom("room1"));
        assertSame(first, registry.getRoom("room1"));
    }

    @Test
    void getOrCreateRoom_isIdempotentForSameId() {
        GameRoom first = registry.getOrCreateRoom("match1");
        createdRooms.add(first);

        assertSame(first, registry.getOrCreateRoom("match1"));
    }

    @Test
    void getRoom_unknownId_returnsNull() {
        assertNull(registry.getRoom("does-not-exist"));
    }

    @Test
    void bindParticipant_registersPlayerSessionAndUsernameLookups() {
        GameRoom room = createRoom("room1");
        WebSocketSession session = session("s1");

        registry.bindParticipant(session, "alice", room, 'W');

        assertEquals("alice", registry.getPlayer(session).username());
        assertEquals('W', registry.getPlayer(session).color());
        assertSame(room, registry.getRoomForSession(session));
        assertSame(room, registry.getActiveRoomForUsername("alice"));
    }

    @Test
    void lookups_byIdOnly_resolveSessionsBoundElsewhere() {
        // A NATS handler only ever has the session id (or a fresh adapter for it).
        GameRoom room = createRoom("room1");
        registry.bindParticipant(session("s1"), "alice", room, 'W');

        assertEquals("alice", registry.getPlayerBySessionId("s1").username());
        assertSame(room, registry.getRoomForSessionId("s1"));
        assertSame(room, registry.getRoomForSession(new NatsWebSocketSessionAdapter("s1")));
    }

    @Test
    void sessionsAreKeptApartById() {
        GameRoom room = createRoom("room1");
        registry.bindParticipant(session("s1"), "alice", room, 'W');
        registry.bindParticipant(session("s2"), "bob", room, 'B');

        assertEquals("alice", registry.getPlayerBySessionId("s1").username());
        assertEquals("bob", registry.getPlayerBySessionId("s2").username());
    }

    @Test
    void bindSpectator_registersPlayerAndSessionButNotUsernameLookup() {
        GameRoom room = createRoom("room1");
        WebSocketSession session = session("s1");

        registry.bindSpectator(session, "carol", room);

        assertEquals("carol", registry.getPlayer(session).username());
        assertEquals('-', registry.getPlayer(session).color());
        assertSame(room, registry.getRoomForSession(session));
        assertNull(registry.getActiveRoomForUsername("carol"));
    }

    @Test
    void registerPlayerInfo_setsPlayerWithoutBindingRoom() {
        WebSocketSession session = session("s1");

        registry.registerPlayerInfo(session, "dave", 'W');

        assertEquals("dave", registry.getPlayer(session).username());
        assertNull(registry.getRoomForSession(session));
    }

    @Test
    void getActiveRoomForUsername_returnsNull_whenNeverBound() {
        assertNull(registry.getActiveRoomForUsername("ghost"));
    }

    @Test
    void getActiveRoomForUsername_returnsNull_onceRoomEnded() {
        GameRoom room = createRoom("room1");
        registry.bindParticipant(session("s1"), "alice", room, 'W');

        room.endGame(null, null, "DRAW");

        assertNull(registry.getActiveRoomForUsername("alice"));
    }

    @Test
    void dropSession_removesBookkeeping_andReturnsRoom() {
        GameRoom room = createRoom("room1");
        WebSocketSession session = session("s1");
        registry.bindParticipant(session, "alice", room, 'W');

        GameRoom dropped = registry.dropSession(session);

        assertSame(room, dropped);
        assertNull(registry.getPlayer(session));
        assertNull(registry.getRoomForSession(session));
        // usernameToRoom is deliberately kept so the player can still reconnect.
        assertSame(room, registry.getActiveRoomForUsername("alice"));
    }

    @Test
    void dropSession_viaNatsAdapter_removesTheOriginalBinding() {
        GameRoom room = createRoom("room1");
        registry.bindParticipant(session("s1"), "alice", room, 'W');

        assertSame(room, registry.dropSession(new NatsWebSocketSessionAdapter("s1")));
        assertNull(registry.getPlayerBySessionId("s1"));
    }

    @Test
    void dropSession_unknownSession_returnsNull() {
        assertNull(registry.dropSession(session("never-bound")));
    }

    @Test
    void unregisterRoomIfAbandoned_removesRoomAndUsernameEntries() {
        GameRoom room = createRoom("room1");
        registry.bindParticipant(session("s1"), "alice", room, 'W');

        registry.unregisterRoomIfAbandoned(room);

        assertNull(registry.getRoom("room1"));
        assertNull(registry.getActiveRoomForUsername("alice"));
        createRoom("room1"); // the id is free to reuse
    }

    @Test
    void endedRoom_isRemovedFromRegistry() {
        GameRoom room = createRoom("room1");
        WebSocketSession white = session("w1");
        WebSocketSession black = session("b1");
        room.addPlayer(white, "alice");
        registry.bindParticipant(white, "alice", room, 'W');
        room.addPlayer(black, "bob");
        registry.bindParticipant(black, "bob", room, 'B');

        room.endGame("alice", "bob", "RESIGN_DISCONNECT");

        // Cleanup runs shortly after GAME_OVER is broadcast, on the room's own scheduler.
        awaitTrue(() -> registry.getRoom("room1") == null, "ended room was never removed");
        assertNull(registry.getActiveRoomForUsername("alice"));
        assertNull(registry.getActiveRoomForUsername("bob"));
    }
}

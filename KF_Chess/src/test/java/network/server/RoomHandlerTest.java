package network.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.network.server.connection.RoomHandler;
import org.example.network.server.connection.RoomNatsSubscriber;
import org.example.network.server.room.GameRoom;
import org.example.network.server.room.RoomRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;

import static network.server.ServerTestSupport.session;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** CREATE_ROOM handling (formerly in MessageHandler) and its NATS entry point. */
class RoomHandlerTest {

    private ServerTestSupport.StubbedInfrastructure infra;
    private RoomHandler roomHandler;
    private RoomRegistry registry;
    private WebSocketSession session;

    @BeforeEach
    void setUp() {
        infra = new ServerTestSupport.StubbedInfrastructure();
        roomHandler = new RoomHandler(new ObjectMapper());
        registry = new RoomRegistry();
        session = session("s1");
    }

    @AfterEach
    void tearDown() {
        GameRoom room = registry.getRoom("room1");
        if (room != null) room.shutdown();
        infra.close();
    }

    private String onlyReply() throws Exception {
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(captor.capture());
        return captor.getValue().getPayload();
    }

    @Test
    void createRoom_success_seatsCreatorAsWhite_andAccepts() throws Exception {
        roomHandler.processCreateRoomRequest(session,
                "{\"type\":\"CREATE_ROOM\",\"roomId\":\"room1\",\"username\":\"alice\"}", registry);

        GameRoom room = registry.getRoom("room1");
        assertNotNull(room);
        assertEquals("alice", room.getWhiteUsername());
        assertEquals("alice", registry.getPlayer(session).username());
        assertEquals('W', registry.getPlayer(session).color());
        assertSame(room, registry.getRoomForSession(session));
        assertTrue(onlyReply().contains("CREATE_ACCEPTED"));
    }

    @Test
    void createRoom_emptyRoomId_isRejected() throws Exception {
        roomHandler.processCreateRoomRequest(session,
                "{\"type\":\"CREATE_ROOM\",\"roomId\":\"  \",\"username\":\"alice\"}", registry);

        assertTrue(onlyReply().contains("CREATE_REJECTED"));
        assertNull(registry.getPlayer(session));
    }

    @Test
    void createRoom_emptyUsername_isRejected() throws Exception {
        roomHandler.processCreateRoomRequest(session,
                "{\"type\":\"CREATE_ROOM\",\"roomId\":\"room1\"}", registry);

        assertTrue(onlyReply().contains("Username cannot be empty"));
        assertNull(registry.getRoom("room1"));
    }

    @Test
    void createRoom_duplicateId_isRejected_andExistingRoomUntouched() throws Exception {
        GameRoom existing = registry.tryCreateRoom("room1");

        roomHandler.processCreateRoomRequest(session,
                "{\"type\":\"CREATE_ROOM\",\"roomId\":\"room1\",\"username\":\"alice\"}", registry);

        assertTrue(onlyReply().contains("already taken"));
        assertSame(existing, registry.getRoom("room1"));
        assertNull(existing.getWhiteUsername());
    }

    @Test
    void createRoom_malformedJson_isRejected() throws Exception {
        roomHandler.processCreateRoomRequest(session, "{not json", registry);

        assertTrue(onlyReply().contains("Invalid request payload"));
    }

    @Test
    void natsSubscriber_routesCreateRoom_andRepliesToSessionOutbox() {
        new RoomNatsSubscriber(roomHandler, registry);

        infra.deliver("room.requests.*", "room.requests.s1",
                "{\"type\":\"CREATE_ROOM\",\"roomId\":\"room1\",\"username\":\"alice\"}");

        assertNotNull(registry.getRoom("room1"));
        assertEquals("alice", registry.getPlayerBySessionId("s1").username());
        List<String> replies = infra.payloadsTo("gateway.outbound.s1");
        assertEquals(1, replies.size());
        assertTrue(replies.get(0).contains("CREATE_ACCEPTED"));
    }

    @Test
    void natsSubscriber_ignoresOtherTypes() {
        RoomHandler spyHandler = spy(roomHandler);
        new RoomNatsSubscriber(spyHandler, registry);

        infra.deliver("room.requests.*", "room.requests.s1", "{\"type\":\"JOIN_ROOM\"}");

        verify(spyHandler, never()).processCreateRoomRequest(any(), anyString(), any());
    }
}

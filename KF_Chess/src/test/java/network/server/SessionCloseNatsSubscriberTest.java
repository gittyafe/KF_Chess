package network.server;

import org.example.network.server.connection.SessionCloseNatsSubscriber;
import org.example.network.server.room.GameRoom;
import org.example.network.server.room.PlayerInfo;
import org.example.network.server.room.RoomRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Disconnect handling moved here from ChessWebSocketHandler: the gateway only publishes gateway.session.closed. */
class SessionCloseNatsSubscriberTest {

    private ServerTestSupport.StubbedInfrastructure infra;
    private RoomRegistry registry;

    @BeforeEach
    void setUp() {
        infra = new ServerTestSupport.StubbedInfrastructure();
        registry = mock(RoomRegistry.class);
        new SessionCloseNatsSubscriber(registry);
    }

    @AfterEach
    void tearDown() {
        infra.close();
    }

    private void closeSession(String sessionId) {
        infra.deliver("gateway.session.closed", "gateway.session.closed", sessionId);
    }

    @Test
    void seatedPlayerDisconnects_notifiesRoom_andDropsSession() {
        GameRoom room = mock(GameRoom.class);
        when(registry.getPlayerBySessionId("s1")).thenReturn(new PlayerInfo("alice", 'W'));
        when(registry.getRoomForSessionId("s1")).thenReturn(room);

        closeSession("s1");

        verify(room).handleUserDisconnected("alice");
        verify(registry).dropSession(argThat(s -> "s1".equals(s.getId())));
    }

    @Test
    void sessionWithoutRoom_onlyDropsSession() {
        when(registry.getPlayerBySessionId("s1")).thenReturn(new PlayerInfo("alice", 'W'));
        when(registry.getRoomForSessionId("s1")).thenReturn(null);

        closeSession("s1");

        verify(registry).dropSession(argThat(s -> "s1".equals(s.getId())));
    }

    @Test
    void unknownSession_stillDropsAnyLeftoverBookkeeping() {
        GameRoom room = mock(GameRoom.class);
        when(registry.getRoomForSessionId("s1")).thenReturn(room);

        closeSession("s1");

        verify(room, never()).handleUserDisconnected(anyString());
        verify(registry).dropSession(argThat(s -> "s1".equals(s.getId())));
    }

    @Test
    void registryFailure_isContained() {
        when(registry.getPlayerBySessionId("s1")).thenThrow(new IllegalStateException("boom"));

        assertDoesNotThrow(() -> closeSession("s1"));
    }
}

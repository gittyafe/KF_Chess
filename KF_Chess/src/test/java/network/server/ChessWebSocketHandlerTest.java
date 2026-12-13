package network.server;

import org.example.network.server.connection.ChessWebSocketHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;

import static network.server.ServerTestSupport.session;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * ChessWebSocketHandler is a stateless gateway: it runs no game logic, it
 * only translates between client WebSocket frames and NATS subjects.
 */
class ChessWebSocketHandlerTest {

    private ServerTestSupport.StubbedInfrastructure infra;
    private ChessWebSocketHandler handler;
    private WebSocketSession session;

    @BeforeEach
    void setUp() {
        infra = new ServerTestSupport.StubbedInfrastructure();
        handler = new ChessWebSocketHandler();
        session = session("s1");
    }

    @AfterEach
    void tearDown() {
        infra.close();
    }

    // ---------- inbound: client -> NATS ----------

    @ParameterizedTest
    @CsvSource({
            "LOGIN, auth.requests.s1",
            "RECONNECT, auth.requests.s1",
            "JOIN_ROOM, auth.requests.s1",
            "JOIN_MATCH, auth.requests.s1",
            "CREATE_ROOM, room.requests.s1",
            "FIND_MATCH, matchmaking.requests.s1",
            "CANCEL_MATCHMAKING, matchmaking.requests.s1",
            "MOVE_REQUEST, game.commands.s1",
            "SOME_UNKNOWN_TYPE, game.commands.s1"
    })
    void handleTextMessage_jsonPayload_isRoutedToSubjectByType(String type, String expectedSubject) {
        String payload = "{\"type\":\"" + type + "\"}";

        handler.handleTextMessage(session, new TextMessage(payload));

        assertEquals(List.of(new ServerTestSupport.Published(expectedSubject, payload)), infra.published());
    }

    @Test
    void handleTextMessage_rawProtocolString_isRoutedToGameCommands() {
        handler.handleTextMessage(session, new TextMessage("WPe2e4"));

        assertEquals(List.of("WPe2e4"), infra.payloadsTo("game.commands.s1"));
    }

    @Test
    void handleTextMessage_malformedJson_isDroppedWithoutThrowing() {
        assertDoesNotThrow(() -> handler.handleTextMessage(session, new TextMessage("{not json")));

        assertTrue(infra.published().isEmpty());
    }

    @Test
    void afterConnectionClosed_publishesSessionClosedWithSessionId() {
        handler.afterConnectionEstablished(session);

        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        assertEquals(List.of("s1"), infra.payloadsTo("gateway.session.closed"));
    }

    // ---------- outbound: NATS -> client ----------

    @Test
    void outboundMessage_forConnectedSession_isForwardedToThatSocket() throws Exception {
        WebSocketSession other = session("s2");
        handler.afterConnectionEstablished(session);
        handler.afterConnectionEstablished(other);

        infra.deliver("gateway.outbound.*", "gateway.outbound.s1", "{\"type\":\"LOGIN_SUCCESS\"}");

        verify(session).sendMessage(new TextMessage("{\"type\":\"LOGIN_SUCCESS\"}"));
        verify(other, never()).sendMessage(any());
    }

    @Test
    void outboundMessage_forUnknownSession_isDropped() throws Exception {
        handler.afterConnectionEstablished(session);

        infra.deliver("gateway.outbound.*", "gateway.outbound.someone-else", "{}");

        verify(session, never()).sendMessage(any());
    }

    @Test
    void outboundMessage_afterSessionClosed_isNotSent() throws Exception {
        handler.afterConnectionEstablished(session);
        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        infra.deliver("gateway.outbound.*", "gateway.outbound.s1", "{}");

        verify(session, never()).sendMessage(any());
    }

    @Test
    void outboundMessage_socketNoLongerOpen_isNotSent() throws Exception {
        handler.afterConnectionEstablished(session);
        when(session.isOpen()).thenReturn(false);

        infra.deliver("gateway.outbound.*", "gateway.outbound.s1", "{}");

        verify(session, never()).sendMessage(any());
    }

    @Test
    void outboundMessage_sendThrows_doesNotPropagate() throws Exception {
        handler.afterConnectionEstablished(session);
        doThrow(new RuntimeException("socket broken")).when(session).sendMessage(any());

        assertDoesNotThrow(() ->
                infra.deliver("gateway.outbound.*", "gateway.outbound.s1", "{}"));
    }
}

package network.server;

import org.example.network.server.connection.AuthHandler;
import org.example.network.server.connection.AuthNatsSubscriber;
import org.example.network.server.room.RoomRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthNatsSubscriberTest {

    private ServerTestSupport.StubbedInfrastructure infra;
    private AuthHandler authHandler;
    private RoomRegistry registry;

    @BeforeEach
    void setUp() {
        infra = new ServerTestSupport.StubbedInfrastructure();
        authHandler = mock(AuthHandler.class);
        registry = mock(RoomRegistry.class);
        new AuthNatsSubscriber(authHandler, registry);
    }

    @AfterEach
    void tearDown() {
        infra.close();
    }

    private void send(String payload) {
        infra.deliver("auth.requests.*", "auth.requests.s1", payload);
    }

    private static WebSocketSession sessionS1() {
        return argThat(s -> "s1".equals(s.getId()));
    }

    @Test
    void login_routesToLoginHandler_withSessionIdFromSubject() {
        String payload = "{\"type\":\"LOGIN\",\"username\":\"a\",\"password\":\"p\"}";

        send(payload);

        verify(authHandler).processLoginRequest(sessionS1(), eq(payload), same(registry));
        verifyNoMoreInteractions(authHandler);
    }

    @Test
    void reconnect_routesToReconnectHandler() {
        String payload = "{\"type\":\"RECONNECT\",\"username\":\"a\",\"password\":\"p\"}";

        send(payload);

        verify(authHandler).processReconnectRequest(sessionS1(), eq(payload), same(registry));
        verifyNoMoreInteractions(authHandler);
    }

    @Test
    void joinRoom_routesToJoinRoomHandler() {
        String payload = "{\"type\":\"JOIN_ROOM\",\"username\":\"a\",\"password\":\"p\",\"roomId\":\"r1\"}";

        send(payload);

        verify(authHandler).processJoinRoomRequest(sessionS1(), eq(payload), same(registry));
        verifyNoMoreInteractions(authHandler);
    }

    @Test
    void joinMatch_routesToJoinMatchHandler() {
        String payload = "{\"type\":\"JOIN_MATCH\",\"username\":\"a\",\"password\":\"p\",\"roomId\":\"r1\"}";

        send(payload);

        verify(authHandler).processJoinMatchRequest(sessionS1(), eq(payload), same(registry));
        verifyNoMoreInteractions(authHandler);
    }

    @Test
    void unknownType_isIgnored() {
        send("{\"type\":\"NOT_A_REAL_TYPE\"}");

        verifyNoInteractions(authHandler);
    }

    @Test
    void handlerResponse_isPublishedToTheRequestingSessionsOutbox() {
        doAnswer(inv -> {
            WebSocketSession virtualSession = inv.getArgument(0);
            virtualSession.sendMessage(new TextMessage("{\"type\":\"LOGIN_SUCCESS\"}"));
            return null;
        }).when(authHandler).processLoginRequest(any(), anyString(), any());

        send("{\"type\":\"LOGIN\",\"username\":\"a\",\"password\":\"p\"}");

        assertEquals(List.of("{\"type\":\"LOGIN_SUCCESS\"}"), infra.payloadsTo("gateway.outbound.s1"));
    }
}

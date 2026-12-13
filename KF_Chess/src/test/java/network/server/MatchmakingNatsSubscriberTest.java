package network.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.database.UserRepository;
import org.example.network.server.connection.MatchmakingNatsSubscriber;
import org.example.network.server.room.MatchmakingManager;
import org.example.network.server.room.PlayerInfo;
import org.example.network.server.room.RoomRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MatchmakingNatsSubscriberTest {

    private ServerTestSupport.StubbedInfrastructure infra;
    private MatchmakingManager matchmakingManager;
    private RoomRegistry registry;
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        infra = new ServerTestSupport.StubbedInfrastructure();
        matchmakingManager = mock(MatchmakingManager.class);
        registry = mock(RoomRegistry.class);
        userRepository = mock(UserRepository.class);
        new MatchmakingNatsSubscriber(matchmakingManager, registry, userRepository, new ObjectMapper());
    }

    @AfterEach
    void tearDown() {
        infra.close();
    }

    private void send(String payload) {
        infra.deliver("matchmaking.requests.*", "matchmaking.requests.s1", payload);
    }

    private String singleReply() {
        List<String> replies = infra.payloadsTo("gateway.outbound.s1");
        assertEquals(1, replies.size(), "expected exactly one reply, got " + replies);
        return replies.get(0);
    }

    @Test
    void findMatch_loggedInPlayer_isQueuedWithTheirRating() {
        when(registry.getPlayerBySessionId("s1")).thenReturn(new PlayerInfo("alice", 'W'));
        when(userRepository.getRatingAsync("alice")).thenReturn(CompletableFuture.completedFuture(1400));

        send("{\"type\":\"FIND_MATCH\"}");

        verify(matchmakingManager).addToQueue(argThat(s -> "s1".equals(s.getId())), eq("alice"), eq(1400));
        assertTrue(infra.payloadsTo("gateway.outbound.s1").isEmpty());
    }

    @Test
    void findMatch_notLoggedIn_isRejected() {
        send("{\"type\":\"FIND_MATCH\"}");

        verify(matchmakingManager, never()).addToQueue(any(), anyString(), anyInt());
        assertTrue(singleReply().contains("MATCHMAKING_REJECTED"));
    }

    @Test
    void findMatch_ratingLookupFails_isRejectedWithDatabaseError() {
        when(registry.getPlayerBySessionId("s1")).thenReturn(new PlayerInfo("alice", 'W'));
        when(userRepository.getRatingAsync("alice"))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("db down")));

        send("{\"type\":\"FIND_MATCH\"}");

        verify(matchmakingManager, never()).addToQueue(any(), anyString(), anyInt());
        assertTrue(singleReply().contains("Database error"));
    }

    @Test
    void cancelMatchmaking_removesFromQueue_andConfirms() {
        send("{\"type\":\"CANCEL_MATCHMAKING\"}");

        verify(matchmakingManager).removeFromQueue(argThat(s -> "s1".equals(s.getId())));
        assertTrue(singleReply().contains("MATCHMAKING_CANCELLED"));
    }

    @Test
    void unknownOrMissingType_isIgnored() {
        send("{\"type\":\"NOT_A_REAL_TYPE\"}");
        send("{\"foo\":\"bar\"}");

        verifyNoInteractions(matchmakingManager);
        assertTrue(infra.published().isEmpty());
    }

    @Test
    void malformedJson_isContained() {
        assertDoesNotThrow(() -> send("{not json"));

        verifyNoInteractions(matchmakingManager);
    }
}

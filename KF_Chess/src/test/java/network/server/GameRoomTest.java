package network.server;

import org.example.network.server.room.GameRoom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static network.server.ServerTestSupport.awaitTrue;
import static network.server.ServerTestSupport.session;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GameRoomTest {

    private static final String ROOM_CHANNEL = "game.updates.room1";

    private ServerTestSupport.StubbedInfrastructure infra;
    private GameRoom room;
    private WebSocketSession white;
    private WebSocketSession black;

    @BeforeEach
    void setUp() {
        infra = new ServerTestSupport.StubbedInfrastructure();
        room = new GameRoom("room1");
        white = session("w1");
        black = session("b1");
    }

    @AfterEach
    void tearDown() {
        room.shutdown();
        infra.close();
    }

    private long roomMessagesOfType(String type) {
        return infra.payloadsTo(ROOM_CHANNEL).stream()
                .filter(p -> p.contains("\"type\":\"" + type + "\""))
                .count();
    }

    private void seatBothPlayers() {
        room.addPlayer(white, "alice");
        room.addPlayer(black, "bob");
    }

    @Test
    void addPlayer_first_isWhite_gameNotStartedYet() {
        GameRoom.JoinResult result = room.addPlayer(white, "alice");

        assertEquals(GameRoom.JoinRole.WHITE, result.role());
        assertEquals('W', result.color());
        assertFalse(room.isStarted());
        assertEquals("alice", room.getWhiteUsername());
        assertEquals(0, roomMessagesOfType("GAME_STARTED"));
    }

    @Test
    void addPlayer_second_isBlack_startsGame_andBroadcastsGameStartedOnce() {
        room.addPlayer(white, "alice");
        GameRoom.JoinResult result = room.addPlayer(black, "bob");

        assertEquals(GameRoom.JoinRole.BLACK, result.role());
        assertEquals('B', result.color());
        assertTrue(room.isStarted());
        assertEquals("bob", room.getBlackUsername());
        assertEquals(1, roomMessagesOfType("GAME_STARTED"));
    }

    @Test
    void addPlayer_sameSessionJoiningTwice_keepsOneSeatAndOneSession() {
        room.addPlayer(white, "alice");
        GameRoom.JoinResult result = room.addPlayer(white, "alice");

        assertEquals(GameRoom.JoinRole.WHITE, result.role());
        assertNull(room.getBlackUsername());
        assertFalse(room.isStarted());
        assertEquals(1, room.getSessions().size());
    }

    @Test
    void addPlayer_seatedUserFromNewSession_rebindsSeatWithoutRestartingGame() {
        seatBothPlayers();
        WebSocketSession secondWindow = session("w2");

        GameRoom.JoinResult result = room.addPlayer(secondWindow, "alice");

        assertEquals(GameRoom.JoinRole.WHITE, result.role());
        assertEquals(2, room.getSessions().size());
        assertTrue(room.getSessions().stream().anyMatch(s -> s.getId().equals("w2")));
        assertEquals(1, roomMessagesOfType("GAME_STARTED"));
    }

    @Test
    void addPlayer_third_isSpectator_andGetsPrivateCatchUp() throws Exception {
        seatBothPlayers();
        WebSocketSession spectator = session("spec1");

        GameRoom.JoinResult result = room.addPlayer(spectator, "carol");

        assertEquals(GameRoom.JoinRole.SPECTATOR, result.role());
        assertEquals('-', result.color());
        assertTrue(room.isSpectator(spectator));
        assertFalse(room.isSpectator(white));
        verify(spectator, timeout(2000).times(2)).sendMessage(any());
        assertEquals(1, roomMessagesOfType("GAME_STARTED"));
    }

    @Test
    void getColorForUsername_reflectsSeating() {
        seatBothPlayers();

        assertEquals('W', room.getColorForUsername("alice"));
        assertEquals('B', room.getColorForUsername("bob"));
        assertEquals('-', room.getColorForUsername("carol"));
    }

    @Test
    void endGame_isIdempotent_broadcastsAndCallsBackExactlyOnce() {
        seatBothPlayers();
        AtomicInteger callbacks = new AtomicInteger();
        room.setOnEnded(callbacks::incrementAndGet);

        room.endGame("alice", "bob", "CHECKMATE");
        room.endGame("alice", "bob", "CHECKMATE");

        assertTrue(room.isEnded());
        assertEquals(1, roomMessagesOfType("GAME_OVER"));
        awaitTrue(() -> callbacks.get() == 1, "onEnded callback never ran");
        assertEquals(1, callbacks.get());
    }

    @Test
    void endGame_withNullWinnerLoser_stillBroadcastsGameOver() {
        seatBothPlayers();

        assertDoesNotThrow(() -> room.endGame(null, null, "DRAW"));

        assertTrue(room.isEnded());
        assertEquals(1, roomMessagesOfType("GAME_OVER"));
    }

    @Test
    void endGame_callbackThrows_isContained() {
        seatBothPlayers();
        AtomicInteger attempts = new AtomicInteger();
        room.setOnEnded(() -> {
            attempts.incrementAndGet();
            throw new RuntimeException("callback boom");
        });

        assertDoesNotThrow(() -> room.endGame("alice", "bob", "CHECKMATE"));
        awaitTrue(() -> attempts.get() == 1, "onEnded callback never ran");
    }

    @Test
    void reconnectPlayer_unknownUsername_returnsFalse() {
        seatBothPlayers();

        assertFalse(room.reconnectPlayer(session("x1"), "nobody"));
    }

    @Test
    void reconnectPlayer_validParticipant_rebindsSeat_andSendsStateToNewSessionOnly() throws Exception {
        seatBothPlayers();
        WebSocketSession newSession = session("w2");

        assertTrue(room.reconnectPlayer(newSession, "alice"));

        assertEquals('W', room.getColorForUsername("alice"));
        assertFalse(room.isSpectator(newSession));
        assertTrue(room.isSpectator(white), "old session no longer holds the seat");
        verify(newSession, timeout(2000).times(2)).sendMessage(any());
    }

    @Test
    void reconnectPlayer_afterGameEnded_returnsFalse() {
        seatBothPlayers();
        room.endGame("alice", "bob", "CHECKMATE");

        assertFalse(room.reconnectPlayer(session("w2"), "alice"));
    }

    @Test
    void reconnectPlayer_duringCountdown_cancelsIt() {
        seatBothPlayers();
        room.handleUserDisconnected("alice");

        room.reconnectPlayer(session("w2"), "alice");

        assertEquals(1, roomMessagesOfType("DISCONNECT_CANCELLED"));
        assertFalse(room.isEnded());
    }

    @Test
    void handleUserDisconnected_seatedPlayerMidGame_startsCountdownNamingOpponentAsWinner() {
        seatBothPlayers();

        room.handleUserDisconnected("alice");

        List<String> countdowns = infra.payloadsTo(ROOM_CHANNEL).stream()
                .filter(p -> p.contains("DISCONNECT_COUNTDOWN")).toList();
        assertEquals(1, countdowns.size());
        assertTrue(countdowns.get(0).contains("\"winnerIfTimeout\":\"bob\""));
        assertFalse(room.isEnded(), "game only ends when the grace period runs out");
    }

    @Test
    void handleUserDisconnected_spectator_isIgnored() {
        seatBothPlayers();
        room.addPlayer(session("spec1"), "carol");

        room.handleUserDisconnected("carol");

        assertEquals(0, roomMessagesOfType("DISCONNECT_COUNTDOWN"));
    }

    @Test
    void handleUserDisconnected_beforeGameStarted_isNoOp() {
        room.addPlayer(white, "alice");

        room.handleUserDisconnected("alice");

        assertEquals(0, roomMessagesOfType("DISCONNECT_COUNTDOWN"));
    }

    @Test
    void handleUserDisconnected_afterGameEnded_isNoOp() {
        seatBothPlayers();
        room.endGame("alice", "bob", "CHECKMATE");

        room.handleUserDisconnected("bob");

        assertEquals(0, roomMessagesOfType("DISCONNECT_COUNTDOWN"));
    }

    @Test
    void handleIncomingPayload_playerDisconnectEvent_startsCountdown() {
        seatBothPlayers();

        room.handleIncomingPayload("{\"type\":\"PLAYER_DISCONNECT\",\"username\":\"bob\"}");

        assertEquals(1, roomMessagesOfType("DISCONNECT_COUNTDOWN"));
    }

    @Test
    void handleIncomingPayload_malformedJson_isContained() {
        seatBothPlayers();

        assertDoesNotThrow(() -> room.handleIncomingPayload("{not json"));
        assertFalse(room.isEnded());
    }

    @Test
    void handlePlayerDisconnect_bySession_startsCountdown() {
        seatBothPlayers();

        room.handlePlayerDisconnect(black);

        assertTrue(infra.payloadsTo(ROOM_CHANNEL).stream()
                .anyMatch(p -> p.contains("DISCONNECT_COUNTDOWN") && p.contains("\"winnerIfTimeout\":\"alice\"")));
    }

    @Test
    void removeSession_dropsFromSessionsList() {
        room.addPlayer(white, "alice");

        room.removeSession(white);

        assertTrue(room.getSessions().isEmpty());
    }
}

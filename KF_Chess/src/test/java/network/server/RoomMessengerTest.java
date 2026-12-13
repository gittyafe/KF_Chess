package network.server;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.engines.GameEngine;
import org.example.engines.GameSnapshot;
import org.example.network.server.room.RoomMessenger;
import org.example.network.server.room.RoomPlayers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;

import static network.server.ServerTestSupport.session;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Room-wide messages are published once to the room's NATS channel
 * ("game.updates.<roomId>"), and GameUpdatesNatsSubscriber fans them out
 * to the sockets -- so these tests assert on what reaches NATS, not on the
 * individual sessions.
 */
class RoomMessengerTest {

    private static final String ROOM_CHANNEL = "game.updates.room1";

    private final ObjectMapper mapper = new ObjectMapper();
    private ServerTestSupport.StubbedInfrastructure infra;
    private RoomPlayers players;
    private GameEngine engine;
    private RoomMessenger messenger;
    private WebSocketSession white;
    private WebSocketSession black;

    @BeforeEach
    void setUp() {
        infra = new ServerTestSupport.StubbedInfrastructure();
        players = new RoomPlayers();
        engine = mock(GameEngine.class);
        messenger = new RoomMessenger("room1", players, engine);

        white = session("w1");
        black = session("b1");
        players.addPlayer(white, "alice", "room1");
        players.addPlayer(black, "bob", "room1");
    }

    @AfterEach
    void tearDown() {
        infra.close();
    }

    private JsonNode onlyRoomMessage() throws Exception {
        List<String> payloads = infra.payloadsTo(ROOM_CHANNEL);
        assertEquals(1, payloads.size(), "expected exactly one room broadcast, got " + payloads);
        return mapper.readTree(payloads.get(0));
    }

    @Test
    void broadcasts_neverWriteToSessionsDirectly() throws Exception {
        messenger.broadcastGameStarted();
        messenger.broadcastEvent("MOVE_LOGGED", List.of());
        messenger.broadcastGameOver("alice", "CHECKMATE");

        verify(white, never()).sendMessage(any());
        verify(black, never()).sendMessage(any());
    }

    @Test
    void broadcastGameStarted_publishesBothPlayerNames() throws Exception {
        messenger.broadcastGameStarted();

        JsonNode msg = onlyRoomMessage();
        assertEquals("GAME_STARTED", msg.get("type").asText());
        assertEquals("alice", msg.get("data").get(0).asText());
        assertEquals("bob", msg.get("data").get(1).asText());
    }

    @Test
    void broadcastGameState_publishesBoardSnapshot() throws Exception {
        when(engine.getSnapshot()).thenReturn(new GameSnapshot(List.of(), false));

        messenger.broadcastGameState();

        JsonNode msg = onlyRoomMessage();
        assertEquals("BOARD_UPDATE", msg.get("type").asText());
        assertTrue(msg.has("snapshot"));
    }

    @Test
    void broadcastGameStateIfChanged_skipsUnchangedSnapshots() {
        when(engine.getSnapshot()).thenReturn(
                new GameSnapshot(List.of(), false),
                new GameSnapshot(List.of(), false),
                new GameSnapshot(List.of(), true));

        messenger.broadcastGameStateIfChanged(); // first state -> sent
        messenger.broadcastGameStateIfChanged(); // identical -> skipped
        messenger.broadcastGameStateIfChanged(); // changed -> sent

        assertEquals(2, infra.payloadsTo(ROOM_CHANNEL).size());
    }

    @Test
    void broadcastEvent_publishesTypeAndData() throws Exception {
        messenger.broadcastEvent("MOVE_LOGGED", List.of("12:00", "e2e4", "W"));

        JsonNode msg = onlyRoomMessage();
        assertEquals("MOVE_LOGGED", msg.get("type").asText());
        assertEquals("e2e4", msg.get("data").get(1).asText());
    }

    @Test
    void broadcastGameOver_withWinner_includesWinnerAndReason() throws Exception {
        messenger.broadcastGameOver("alice", "CHECKMATE");

        JsonNode msg = onlyRoomMessage();
        assertEquals("GAME_OVER", msg.get("type").asText());
        assertEquals("alice", msg.get("winner").asText());
        assertEquals("CHECKMATE", msg.get("reason").asText());
    }

    @Test
    void broadcastGameOver_nullWinner_sendsEmptyStringWinner() throws Exception {
        messenger.broadcastGameOver(null, "RESIGN_DISCONNECT");

        assertEquals("", onlyRoomMessage().get("winner").asText());
    }

    @Test
    void broadcastDisconnectCountdown_includesSecondsAndWinner() throws Exception {
        messenger.broadcastDisconnectCountdown(20, "alice");

        JsonNode msg = onlyRoomMessage();
        assertEquals("DISCONNECT_COUNTDOWN", msg.get("type").asText());
        assertEquals(20, msg.get("seconds").asInt());
        assertEquals("alice", msg.get("winnerIfTimeout").asText());
    }

    @Test
    void broadcastDisconnectCancelled_publishesCancellation() throws Exception {
        messenger.broadcastDisconnectCancelled();

        assertEquals("DISCONNECT_CANCELLED", onlyRoomMessage().get("type").asText());
    }

    @Test
    void broadcastHeartbeat_publishesTimestampOnly() throws Exception {
        messenger.broadcastHeartbeat();

        JsonNode msg = onlyRoomMessage();
        assertEquals("HEARTBEAT", msg.get("type").asText());
        assertTrue(msg.get("data").get(0).asLong() > 0);
    }

    @Test
    void broadcastRaw_publishesPayloadUnchanged() {
        messenger.broadcastRaw("{\"type\":\"RAW\"}");

        assertEquals(List.of("{\"type\":\"RAW\"}"), infra.payloadsTo(ROOM_CHANNEL));
    }

    @Test
    void broadcastRaw_withoutRoomId_publishesNothing() {
        new RoomMessenger(null, players, engine).broadcastRaw("{\"type\":\"RAW\"}");

        assertTrue(infra.published().isEmpty());
    }

    @Test
    void sendGameStateTo_openSession_receivesGameStartedThenBoardUpdate_privately() throws Exception {
        WebSocketSession spectator = session("spec1");
        when(engine.getSnapshot()).thenReturn(new GameSnapshot(List.of(), false));

        messenger.sendGameStateTo(spectator);

        // Runs asynchronously with a short internal delay.
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(spectator, timeout(2000).times(2)).sendMessage(captor.capture());
        assertEquals("GAME_STARTED", mapper.readTree(captor.getAllValues().get(0).getPayload()).get("type").asText());
        assertEquals("BOARD_UPDATE", mapper.readTree(captor.getAllValues().get(1).getPayload()).get("type").asText());

        // A private catch-up must never leak to the opponent/spectators via the room channel.
        assertTrue(infra.payloadsTo(ROOM_CHANNEL).isEmpty());
        verify(white, never()).sendMessage(any());
    }
}

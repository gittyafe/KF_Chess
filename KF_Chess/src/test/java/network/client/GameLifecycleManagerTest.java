package network.client;

import org.example.app.GameLifecycleManager;
import org.example.bus.GameEventBus;
import org.example.controllers.NetworkController;
import org.example.engines.GameHistoryManager;
import org.example.models.Role;
import org.example.view.BoardGeometry;
import org.example.view.ImgRenderer;
import org.example.view.ScoreManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GameLifecycleManagerTest {

    private NetworkController controller;
    private GameLifecycleManager manager;

    @BeforeEach
    void setUp() {
        controller = mock(NetworkController.class);
        manager = new GameLifecycleManager(
                mock(BoardGeometry.class),
                mock(ImgRenderer.class),
                mock(GameHistoryManager.class),
                mock(ScoreManager.class),
                controller);
        manager.registerEventListeners();
    }

    @Test
    void registerEventListeners_doesNotThrow() {
        assertDoesNotThrow(() -> new GameLifecycleManager(
                mock(BoardGeometry.class), mock(ImgRenderer.class),
                mock(GameHistoryManager.class), mock(ScoreManager.class), controller)
                .registerEventListeners());
    }

    @Test
    void loginSuccess_updatesCurrentUsername_reflectedInSubsequentRoleAssignment() {
        manager.setCurrentUsername("someone-else");
        GameEventBus.getInstance().publish("LOGIN_SUCCESS", new Object[]{ "alice", 'W', 1200 });

        GameEventBus.getInstance().publish("GAME_STARTED", new Object[]{ "alice", "bob" });

        verify(controller, timeout(500)).setRole(Role.WHITE);
    }

    @Test
    void gameStarted_currentUserIsWhite_assignsWhiteRole() {
        manager.setCurrentUsername("alice");

        GameEventBus.getInstance().publish("GAME_STARTED", new Object[]{ "alice", "bob" });

        verify(controller, timeout(500)).setRole(Role.WHITE);
    }

    @Test
    void gameStarted_currentUserIsBlack_assignsBlackRole() {
        manager.setCurrentUsername("bob");

        GameEventBus.getInstance().publish("GAME_STARTED", new Object[]{ "alice", "bob" });

        verify(controller, timeout(500)).setRole(Role.BLACK);
    }

    @Test
    void gameStarted_currentUserIsNeitherSeat_assignsSpectatorRole() {
        manager.setCurrentUsername("carol");

        GameEventBus.getInstance().publish("GAME_STARTED", new Object[]{ "alice", "bob" });

        verify(controller, timeout(500)).setRole(Role.SPECTATOR);
    }

    @Test
    void gameStarted_usernameComparisonIsCaseInsensitive() {
        manager.setCurrentUsername("ALICE");

        GameEventBus.getInstance().publish("GAME_STARTED", new Object[]{ "alice", "bob" });

        verify(controller, timeout(500)).setRole(Role.WHITE);
    }

    @Test
    void matchFound_updatesRoomId_andRepublishesJoinRequest() {
        java.util.concurrent.atomic.AtomicReference<Object> received = new java.util.concurrent.atomic.AtomicReference<>();
        GameEventBus.getInstance().subscribe("REQUEST_JOIN_MATCH_ROOM", received::set);

        GameEventBus.getInstance().publish("MATCH_FOUND", new Object[]{ "match_42", "bob" });

        assertEquals("match_42", received.get());
    }
}

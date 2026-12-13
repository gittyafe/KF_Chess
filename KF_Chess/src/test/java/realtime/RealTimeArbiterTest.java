package realtime;

import org.example.models.Piece;
import org.example.models.Position;
import org.example.models.MovingPiece;
import org.example.realtime.RealTimeArbiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RealTimeArbiterTest {

    private RealTimeArbiter rta;
    private Piece mockPiece;
    private Position dummyPosition;

    @BeforeEach
    void setUp() {
        rta = new RealTimeArbiter();
        dummyPosition = new Position(3, 3);
        mockPiece = new Piece(1, 'w', 'P', dummyPosition);
    }

    @Nested
    @DisplayName("Active Motion Lifecycle")
    class MotionTests {

        @Test
        @DisplayName("Setting active motion should activate state and calculate correct MS duration")
        void setActiveMotion_ValidParams_SetsCorrectStateAndTime() {
            rta.setActiveMotion(3, mockPiece, new Position(6, 3));

            assertTrue(rta.hasActiveMotion());
            assertFalse(rta.hasActiveJump());

            List<MovingPiece> finished = rta.updateTime(2999);
            assertTrue(finished.isEmpty());
            assertTrue(rta.hasActiveMotion());

            finished = rta.updateTime(1);
            assertEquals(1, finished.size());
            assertFalse(finished.get(0).isJump());
            assertFalse(rta.hasActiveMotion());
        }
    }

    @Nested
    @DisplayName("Active Jump Lifecycle")
    class JumpTests {

        @Test
        @DisplayName("Setting active jump should activate state and expire exactly after 1000ms")
        void setActiveJump_ValidPiece_ExpiresAfterOneSecond() {
            rta.setActiveJump(mockPiece);

            assertTrue(rta.hasActiveJump());
            assertFalse(rta.hasActiveMotion());

            List<MovingPiece> finished = rta.updateTime(500);
            assertTrue(finished.isEmpty());

            finished = rta.updateTime(500);
            assertEquals(1, finished.size());
            assertTrue(finished.get(0).isJump());
            assertFalse(rta.hasActiveJump());
        }
    }
}
package rules;

import org.example.models.Position;
import org.example.rules.MoveGeometry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class MoveGeometryTest {

    private final int BOARD_HEIGHT = 8;

    @Nested
    @DisplayName("Rook (R) Geometry Tests")
    class RookTests {
        @ParameterizedTest
        @CsvSource({
                "4, 4, 4, 7, true",
                "4, 4, 4, 1, true",
                "4, 4, 7, 4, true",
                "4, 4, 1, 4, true",
                "4, 4, 5, 5, false"
        })
        @DisplayName("Rook moves should only be horizontal or vertical")
        void isDirectionValid_RookGeometry(int srcR, int srcC, int destR, int destC, boolean expected) {
            assertTrue(runTest('R', srcR, srcC, destR, destC, 'w', false) == expected);
        }
    }

    @Nested
    @DisplayName("Bishop (B) Geometry Tests")
    class BishopTests {
        @ParameterizedTest
        @CsvSource({
                "4, 4, 6, 6, true",
                "4, 4, 2, 2, true",
                "4, 4, 2, 6, true",
                "4, 4, 4, 5, false"
        })
        @DisplayName("Bishop moves should only be perfectly diagonal")
        void isDirectionValid_BishopGeometry(int srcR, int srcC, int destR, int destC, boolean expected) {
            assertEquals(expected, runTest('B', srcR, srcC, destR, destC, 'w', false));
        }
    }

    @Nested
    @DisplayName("Knight (N) Geometry Tests")
    class KnightTests {
        @ParameterizedTest
        @CsvSource({
                "4, 4, 6, 5, true",
                "4, 4, 5, 6, true",
                "4, 4, 2, 3, true",
                "4, 4, 4, 6, false",
                "4, 4, 5, 5, false"
        })
        @DisplayName("Knight moves must strictly follow the L-shape (2x1 or 1x2)")
        void isDirectionValid_KnightGeometry(int srcR, int srcC, int destR, int destC, boolean expected) {
            assertEquals(expected, runTest('N', srcR, srcC, destR, destC, 'w', false));
        }
    }

    @Nested
    @DisplayName("Pawn (P) Geometry Tests")
    class PawnTests {

        @ParameterizedTest
        @CsvSource({
                "6, 4, 5, 4, w, false, true",
                "6, 4, 4, 4, w, false, true",
                "5, 4, 3, 4, w, false, false",
                "6, 4, 5, 5, w, true, true",
                "6, 4, 5, 5, w, false, false",
                "6, 4, 5, 4, w, true, false"
        })
        @DisplayName("White Pawn movement logic and edge cases")
        void isDirectionValid_WhitePawn(int srcR, int srcC, int destR, int destC, char color, boolean isCapture, boolean expected) {
            assertEquals(expected, runTest('P', srcR, srcC, destR, destC, color, isCapture));
        }

        @ParameterizedTest
        @CsvSource({
                "1, 4, 2, 4, b, false, true",
                "1, 4, 3, 4, b, false, true",
                "2, 4, 4, 4, b, false, false",
                "1, 4, 2, 5, b, true, true"
        })
        @DisplayName("Black Pawn movement logic and edge cases")
        void isDirectionValid_BlackPawn(int srcR, int srcC, int destR, int destC, char color, boolean isCapture, boolean expected) {
            assertEquals(expected, runTest('P', srcR, srcC, destR, destC, color, isCapture));
        }
    }

    private boolean runTest(char type, int srcR, int srcC, int destR, int destC, char color, boolean isCapture) {
        return MoveGeometry.isDirectionValid(type, new Position(srcR, srcC), new Position(destR, destC), color, isCapture, BOARD_HEIGHT);
    }
}
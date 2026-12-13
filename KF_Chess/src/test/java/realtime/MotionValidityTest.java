package realtime;

import org.example.models.Board;
import org.example.models.Piece;
import org.example.models.Position;
import org.example.realtime.MotionValidity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class MotionValidityTest {

    @Mock
    private Board board;

    private MotionValidity motion;

    @BeforeEach
    void setUp() {
        lenient().when(board.getHeight()).thenReturn(8);
        motion = new MotionValidity();
    }

    @Nested
    @DisplayName("Sliding Pieces Path Blocking Tests")
    class PathBlockingTests {

        @Test
        @DisplayName("Should return true for sliding piece when path is completely clear")
        void isValidMove_ClearPath_ReturnsTrue() {
            Piece rook = new Piece(1, 'w', 'R', new Position(0, 0));
            Position src = new Position(0, 0);
            Position dest = new Position(0, 4);

            lenient().when(board.queryPieceAt(anyInt(), anyInt())).thenReturn(null);
            lenient().when(board.queryPieceAt(any(Position.class))).thenReturn(null);

            boolean result = motion.isValidMove(rook, src, dest, board);

            assertTrue(result);
        }

        @Test
        @DisplayName("Should return false when the path of a sliding piece is blocked by another piece")
        void isValidMove_BlockedPath_ReturnsFalse() {
            Piece slidingPiece = new Piece(1, 'w', 'R', new Position(0, 0));
            Position src = new Position(0, 0);
            Position dest = new Position(0, 4);

            Piece blockingPiece = new Piece(2, 'b', 'P', new Position(0, 2));

            doReturn(null).when(board).queryPieceAt(any(Position.class));

            doAnswer(invocation -> {
                int row = invocation.getArgument(0, Integer.class);
                int col = invocation.getArgument(1, Integer.class);

                if (row == 0 && col == 2) {
                    return blockingPiece;
                }
                return null;
            }).when(board).queryPieceAt(anyInt(), anyInt());

            boolean result = motion.isValidMove(slidingPiece, src, dest, board);

            assertFalse(result, "Should return false because the path is blocked at (0,2)");
        }
    }

    @Nested
    @DisplayName("Pawn Contextual Obstacles Tests")
    class PawnObstacleTests {

        @Test
        @DisplayName("Pawn double step should fail if the intermediate square is blocked")
        void isValidMove_PawnDoubleStepBlocked_ReturnsFalse() {
            Piece pawn = new Piece(1, 'w', 'P', new Position(6, 4));
            Position src = new Position(6, 4);
            Position dest = new Position(4, 4);

            lenient().when(board.queryPieceAt(dest)).thenReturn(null);
            lenient().when(board.queryPieceAt(any(Position.class))).thenReturn(null);
            lenient().when(board.queryPieceAt(5, 4)).thenReturn(new Piece(2, 'b', 'P', new Position(5, 4)));

            boolean result = motion.isValidMove(pawn, src, dest, board);

            assertFalse(result, "Pawn double-step should fail if the skipped square contains a piece");
        }

        @Test
        @DisplayName("Pawn double step should succeed if the intermediate square is empty")
        void isValidMove_PawnDoubleStepClear_ReturnsTrue() {
            Piece pawn = new Piece(1, 'w', 'P', new Position(6, 4));
            Position src = new Position(6, 4);
            Position dest = new Position(4, 4);

            lenient().when(board.queryPieceAt(dest)).thenReturn(null);
            lenient().when(board.queryPieceAt(any(Position.class))).thenReturn(null);
            lenient().when(board.queryPieceAt(anyInt(), anyInt())).thenReturn(null);

            boolean result = motion.isValidMove(pawn, src, dest, board);

            assertTrue(result);
        }
    }

    @Nested
    @DisplayName("Invalid Geometry Safeguard")
    class GeometrySafeguardTests {

        @Test
        @DisplayName("Should immediately return false if the movement direction breaks chess geometry rules")
        void isValidMove_InvalidGeometry_ReturnsFalse() {
            Piece bishop = new Piece(1, 'w', 'B', new Position(0, 0));
            Position src = new Position(0, 0);
            Position dest = new Position(0, 5);

            boolean result = motion.isValidMove(bishop, src, dest, board);

            assertFalse(result);
            verify(board, never()).queryPieceAt(anyInt(), anyInt());
        }
    }
}
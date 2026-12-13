package controllers;

import org.example.controllers.LocalController;
import org.example.engines.GameEngine;
import org.example.models.MoveRequest;
import org.example.models.MoveStatus;
import org.example.models.Piece;
import org.example.models.Position;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ControllerTest {

    @Mock
    private GameEngine gameEngine;

    @InjectMocks
    private LocalController controller;

    @Nested
    @DisplayName("Click and Selection Flow")
    class ClickFlowTests {

        @Test
        @DisplayName("First click on a cell with a piece should select it")
        void click_FirstTimeOnPiece_SelectsPiece() {
            // Arrange - click(col, row) receives board cells, not pixels
            Position targetPos = new Position(2, 1);
            Piece dummyPiece = new Piece(1, 'w', 'P', targetPos);

            when(gameEngine.getPieceAt(any(Position.class))).thenReturn(dummyPiece);

            // Act
            controller.click(1, 2); // col=1, row=2

            // Assert - מוודאים שהקונטרולר פנה למנוע לבדוק אם יש כלי במיקום הנכון
            verify(gameEngine, times(1)).getPieceAt(argThat(pos -> pos.equals(targetPos)));
            verify(gameEngine, never()).requestMove(any(), any());
        }

        @Test
        @DisplayName("First click on an empty cell should not select anything")
        void click_OnEmptyCell_DoesNotSelect() {
            // Arrange
            Position targetPos = new Position(0, 0);
            when(gameEngine.getPieceAt(any(Position.class))).thenReturn(null);

            // Act
            controller.click(0, 0);

            // Assert
            verify(gameEngine).getPieceAt(argThat(pos -> pos.equals(targetPos)));
            verify(gameEngine, never()).requestMove(any(), any());
        }

        @Test
        @DisplayName("Second click after selection should attempt move and clear selection on SUCCESS")
        void click_SecondTimeValidMove_ExecutesAndClearsSelection() {
            // Arrange - לחיצה ראשונה לבחירת הכלי בשורה 0, עמודה 0
            Position srcPos = new Position(0, 0);
            Piece piece = new Piece(1, 'w', 'R', srcPos);
            when(gameEngine.getPieceAt(any(Position.class))).thenReturn(piece);
            controller.click(0, 0);

            // לחיצה שנייה ליעד בשורה 0, עמודה 5
            Position destPos = new Position(0, 5);
            MoveRequest successResponse = new MoveRequest(MoveStatus.SUCCESS, true);
            when(gameEngine.requestMove(any(Position.class), any(Position.class))).thenReturn(successResponse);

            // Act
            controller.click(5, 0);

            // Assert - מוודאים שהתבצעה פנייה למנוע עם מיקום המקור והיעד הנכונים
            verify(gameEngine).requestMove(
                    argThat(p -> p.equals(srcPos)),
                    argThat(p -> p.equals(destPos))
            );

            // Selection was cleared: the next click is a fresh selection, not another move
            controller.click(3, 3);
            verify(gameEngine).getPieceAt(new Position(3, 3));
            verify(gameEngine, times(1)).requestMove(any(), any());
        }

        @Test
        @DisplayName("Second click on same color occupied square should update selected position")
        void click_OnAnotherAllyPiece_UpdatesSelection() {
            // Arrange - בחירת כלי ראשון ב-(0,0)
            Position firstPos = new Position(0, 0);
            Piece firstPiece = new Piece(1, 'w', 'R', firstPos);
            when(gameEngine.getPieceAt(any(Position.class))).thenReturn(firstPiece);
            controller.click(0, 0);

            // לחיצה שנייה על משבצת של כלי מאותו צבע (0,2)
            Position secondPos = new Position(0, 2);
            MoveRequest sameColorResponse = new MoveRequest(MoveStatus.SAME_COLOR_OCCUPIED, false);
            when(gameEngine.requestMove(any(Position.class), any(Position.class))).thenReturn(sameColorResponse);

            // Act
            controller.click(2, 0);

            // Assert
            verify(gameEngine).requestMove(
                    argThat(p -> p.equals(firstPos)),
                    argThat(p -> p.equals(secondPos))
            );

            // The newly selected ally is now the source of the next move
            controller.click(2, 5);
            verify(gameEngine).requestMove(secondPos, new Position(5, 2));
        }

        @Test
        @DisplayName("A rejected move clears the selection")
        void click_InvalidMove_ClearsSelection() {
            when(gameEngine.getPieceAt(any(Position.class))).thenReturn(new Piece(1, 'w', 'R', new Position(0, 0)));
            when(gameEngine.requestMove(any(Position.class), any(Position.class)))
                    .thenReturn(new MoveRequest(MoveStatus.INVALID_MOVE, false));
            controller.click(0, 0);
            controller.click(1, 1);

            controller.click(4, 4);

            verify(gameEngine).getPieceAt(new Position(4, 4));
            verify(gameEngine, times(1)).requestMove(any(), any());
        }
    }

    @Nested
    @DisplayName("Special Actions and Lifecycle")
    class SpecialActionsTests {

        @Test
        @DisplayName("Jump action should forward correct board positions to GameEngine")
        void jump_ValidCoordinates_DelegatesToGameEngine() {
            // Arrange - jump(col=4, row=3)
            Position targetPos = new Position(3, 4);

            // Act
            controller.jump(4, 3);

            // Assert
            verify(gameEngine, times(1)).jumpRequest(argThat(pos -> pos.equals(targetPos)));
        }

        @Test
        @DisplayName("Wait action should forward execution time to GameEngine")
        void wait_ValidDuration_DelegatesToGameEngine() {
            // Act
            controller.wait_(500L);

            // Assert
            verify(gameEngine, times(1)).wait_(500L);
        }

        @Test
        @DisplayName("ClearSelection should reset controller state without throwing exceptions")
        void clearSelection_Called_ExecutesSuccessfully() {
            // Act & Assert
            // מתודה זו פנימית ומאפסת משתנים, נוודא שהיא רצה בצורה חלקה ללא שגיאות
            controller.clearSelection();
        }
    }
}
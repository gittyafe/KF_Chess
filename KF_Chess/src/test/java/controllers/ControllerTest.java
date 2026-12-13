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
            Position targetPos = new Position(2, 1);
            Piece dummyPiece = new Piece(1, 'w', 'P', targetPos);

            when(gameEngine.getPieceAt(any(Position.class))).thenReturn(dummyPiece);

            controller.click(1, 2);

            verify(gameEngine, times(1)).getPieceAt(argThat(pos -> pos.equals(targetPos)));
            verify(gameEngine, never()).requestMove(any(), any());
        }

        @Test
        @DisplayName("First click on an empty cell should not select anything")
        void click_OnEmptyCell_DoesNotSelect() {
            Position targetPos = new Position(0, 0);
            when(gameEngine.getPieceAt(any(Position.class))).thenReturn(null);

            controller.click(0, 0);

            verify(gameEngine).getPieceAt(argThat(pos -> pos.equals(targetPos)));
            verify(gameEngine, never()).requestMove(any(), any());
        }

        @Test
        @DisplayName("Second click after selection should attempt move and clear selection on SUCCESS")
        void click_SecondTimeValidMove_ExecutesAndClearsSelection() {
            Position srcPos = new Position(0, 0);
            Piece piece = new Piece(1, 'w', 'R', srcPos);
            when(gameEngine.getPieceAt(any(Position.class))).thenReturn(piece);
            controller.click(0, 0);

            Position destPos = new Position(0, 5);
            MoveRequest successResponse = new MoveRequest(MoveStatus.SUCCESS, true);
            when(gameEngine.requestMove(any(Position.class), any(Position.class))).thenReturn(successResponse);

            controller.click(5, 0);

            verify(gameEngine).requestMove(
                    argThat(p -> p.equals(srcPos)),
                    argThat(p -> p.equals(destPos))
            );

            controller.click(3, 3);
            verify(gameEngine).getPieceAt(new Position(3, 3));
            verify(gameEngine, times(1)).requestMove(any(), any());
        }

        @Test
        @DisplayName("Second click on same color occupied square should update selected position")
        void click_OnAnotherAllyPiece_UpdatesSelection() {
            Position firstPos = new Position(0, 0);
            Piece firstPiece = new Piece(1, 'w', 'R', firstPos);
            when(gameEngine.getPieceAt(any(Position.class))).thenReturn(firstPiece);
            controller.click(0, 0);

            Position secondPos = new Position(0, 2);
            MoveRequest sameColorResponse = new MoveRequest(MoveStatus.SAME_COLOR_OCCUPIED, false);
            when(gameEngine.requestMove(any(Position.class), any(Position.class))).thenReturn(sameColorResponse);

            controller.click(2, 0);

            verify(gameEngine).requestMove(
                    argThat(p -> p.equals(firstPos)),
                    argThat(p -> p.equals(secondPos))
            );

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
            Position targetPos = new Position(3, 4);

            controller.jump(4, 3);

            verify(gameEngine, times(1)).jumpRequest(argThat(pos -> pos.equals(targetPos)));
        }

        @Test
        @DisplayName("Wait action should forward execution time to GameEngine")
        void wait_ValidDuration_DelegatesToGameEngine() {
            controller.wait_(500L);

            verify(gameEngine, times(1)).wait_(500L);
        }

        @Test
        @DisplayName("ClearSelection should reset controller state without throwing exceptions")
        void clearSelection_Called_ExecutesSuccessfully() {
            controller.clearSelection();
        }
    }
}
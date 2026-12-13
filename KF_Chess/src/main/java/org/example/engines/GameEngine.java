package org.example.engines;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import org.example.models.Board;
import org.example.models.MoveRequest;
import org.example.models.MoveStatus;
import org.example.models.MovingPiece;
import org.example.models.Piece;
import org.example.models.Position;
import org.example.models.State;
import org.example.realtime.MotionValidity;
import org.example.realtime.RealTimeArbiter;

public class GameEngine {
    @Getter
    private Board board;
    private boolean isGameOver = false;
    private RealTimeArbiter rta;
    private MotionValidity motion = new MotionValidity();

    public GameEngine(Board board, RealTimeArbiter rta) {
        this.board = board;
        this.rta = rta;
    }

    public synchronized boolean isGameOver() {
        return isGameOver;
    }

    public synchronized Piece getPieceAt(Position position) {
        return board.queryPieceAt(position);
    }

    public synchronized MoveRequest requestMove(Position from, Position to) {
        Piece piece = board.queryPieceAt(from);

        MoveRequest moveResult = validateMove(piece, from, to);
        if (moveResult.isValid()) {
            setPieceMoving(piece, from, to);
        }
        return moveResult;
    }

    public void setPieceMoving(Piece piece, Position from, Position to) {
        if (piece == null || from == null || to == null) {
            return;
        }
        int distanceCells = Math.max(Math.abs(to.getRow() - from.getRow()),
                Math.abs(to.getColumn() - from.getColumn()));
        rta.setActiveMotion(distanceCells, piece, to);
    }

    public MoveRequest validateMove(Piece piece, Position from, Position to) {
        if (isGameOver)
            return new MoveRequest(MoveStatus.GAME_OVER, false);

        if (piece != null && piece.getState() != State.IDLE)
            return new MoveRequest(MoveStatus.PIECE_ALREADY_IN_MOTION, false);

        if (to != null && (to.getRow() < 0 || to.getColumn() < 0 || to.getRow() >= board.getHeight()
                || to.getColumn() >= board.getWidth())) {
            return new MoveRequest(MoveStatus.OUT_OF_BOUNDS, false);
        }

        if (from != null && (from.getRow() < 0 || from.getColumn() < 0 || from.getRow() >= board.getHeight()
                || from.getColumn() >= board.getWidth())) {
            return new MoveRequest(MoveStatus.OUT_OF_BOUNDS, false);
        }

        if (piece == null) {
            return new MoveRequest(MoveStatus.INVALID_MOVE, false);
        }

        Piece targetPiece = board.queryPieceAt(to);
        if (targetPiece != null && targetPiece.getColor() == piece.getColor()) {
            return new MoveRequest(MoveStatus.SAME_COLOR_OCCUPIED, false);
        }

        if (!motion.isValidMove(piece, from, to, board))
            return new MoveRequest(MoveStatus.INVALID_MOVE, false);

        return new MoveRequest(MoveStatus.SUCCESS, true);
    }

    public synchronized void wait_(long ms) {
        List<MovingPiece> finishedThisTick = rta.updateTime(ms);

        for (MovingPiece finished : finishedThisTick) {
            if (!finished.isJump()) {
                arrivedPiece(finished);
            }
        }
        for (MovingPiece finished : finishedThisTick) {
            if (finished.isJump()) {
                arrivedPiece(finished);
            }
        }
    }

    public synchronized void arrivedPiece(MovingPiece finished) {
        Piece piece = finished.getPiece();

        if (piece.getSquare() == null) {
            return;
        }

        Position destination = finished.getDestination();

        Piece targetPiece = board.queryPieceAt(destination);

        if (targetPiece != null && targetPiece.getState() != State.JUMPING) {
            board.removePiece(targetPiece);

            if (targetPiece.getType() == 'K') {
                isGameOver = true;
            }
            notifyCaptureListeners(targetPiece.getType(), piece.getColor());
        }
        if(piece.getState() == State.JUMPING){
            piece.setState(State.SHORT_REST);
            rta.setShortRest(piece);
        } else if(piece.getState() == State.MOVING){
            String time = "00:" + String.format("%.3f", System.currentTimeMillis() % 60000 / 1000.0);
            notifyMoveListeners(time, piece.getSquare().toString() + destination, piece.getColor());
            rta.setLongRest(piece);
            piece.setState(State.LONG_REST);
        }
        else {
            piece.setState(State.IDLE);
        }
        board.movePiece(piece, destination);
        promoteIfNeeded(piece);
    }

    public synchronized MoveStatus jumpRequest(Position destination) {
        if (isGameOver)
            return MoveStatus.GAME_OVER;
        if (!board.isInsideBounds(destination))
            return MoveStatus.OUT_OF_BOUNDS;

        Piece piece = board.queryPieceAt(destination);
        if (piece == null)
            return MoveStatus.INVALID_MOVE;
        if (rta.hasActiveJump())
            return MoveStatus.ANOTHER_PIECE_MOVING;
        if (piece.getState() != State.IDLE)
            return MoveStatus.PIECE_ALREADY_IN_MOTION;

        rta.setActiveJump(piece);
        return MoveStatus.SUCCESS;
    }

    private void promoteIfNeeded(Piece piece) {
        if (piece.getType() == 'P' && piece.getState() == State.IDLE && piece.getSquare() != null) {
            int targetRow = piece.getSquare().getRow();

            int lastRowForWhite = 0;
            int lastRowForBlack = board.getHeight() - 1;

            if ((piece.getColor() == 'w' && targetRow == lastRowForWhite) ||
                    (piece.getColor() == 'b' && targetRow == lastRowForBlack)) {
                piece.promote('Q');
            }
        }
    }

    public synchronized GameSnapshot getSnapshot() {
        List<PieceSnapshot> pieces = new ArrayList<>();

        for (int r = 0; r < board.getHeight(); r++) {
            for (int c = 0; c < board.getWidth(); c++) {
                Position pos = new Position(r, c);
                Piece piece = getPieceAt(pos);
                if (piece != null) {
                    Position targetPos = pos;
                    if (rta.getMovingPiece(piece.getId()) != null) {
                        targetPos = rta.getMovingPiece(piece.getId()).getDestination();
                    }
                    pieces.add(new PieceSnapshot(
                            piece.getId(),
                            piece.getType(),
                            piece.getColor(),
                            pos,
                            targetPos,
                            piece.getState()
                    ));
                }
            }
        }

        return new GameSnapshot(pieces, isGameOver);
    }

    private final List<MoveListener> moveListeners = new ArrayList<>();

    public void addMoveListener(MoveListener listener) {
        this.moveListeners.add(listener);
    }

    private void notifyMoveListeners(String time, String moveNotation, char color) {
        for (MoveListener listener : moveListeners) {
            listener.onMoveAdded(time, moveNotation, color);
        }
    }

    private final List<CaptureListener> captureListeners = new ArrayList<>();

    public void addCaptureListener(CaptureListener listener) {
        this.captureListeners.add(listener);
    }

    private void notifyCaptureListeners(char capturedType, char capturingColor) {
        for (CaptureListener listener : captureListeners) {
            listener.onPieceCaptured(capturedType, capturingColor);
        }
    }

}

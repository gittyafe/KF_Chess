package org.example.network.server.room;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
public class RoomPlayers {

    private final List<WebSocketSession> sessions = new CopyOnWriteArrayList<>();

    private WebSocketSession whiteSession;
    private String whiteUsername;
    private WebSocketSession blackSession;
    private String blackUsername;
    private volatile boolean started = false;

    public synchronized GameRoom.JoinResult addPlayer(WebSocketSession session, String username, String roomId) {
        if (whiteSession == null) {
            whiteSession = session;
            whiteUsername = username;
            sessions.add(session);
            log.info("[SERVER OUT] Player 1 (White) joined room [" + roomId + "]: " + username);
            return GameRoom.JoinResult.of(GameRoom.JoinRole.WHITE);
        }

        if (blackSession == null) {
            blackSession = session;
            blackUsername = username;
            sessions.add(session);
            started = true;
            log.info("[SERVER OUT] Player 2 (Black) joined room [" + roomId + "]: " + username);
            return GameRoom.JoinResult.of(GameRoom.JoinRole.BLACK);
        }

        sessions.add(session);
        log.info("[SERVER OUT] Spectator joined room [" + roomId + "]: " + username);
        return GameRoom.JoinResult.of(GameRoom.JoinRole.SPECTATOR);
    }

    public synchronized GameRoom.JoinRole seatOf(String username) {
        if (username == null) return null;
        if (username.equalsIgnoreCase(whiteUsername)) return GameRoom.JoinRole.WHITE;
        if (username.equalsIgnoreCase(blackUsername)) return GameRoom.JoinRole.BLACK;
        return null;
    }

    public synchronized boolean reconnect(WebSocketSession newSession, String username) {
        boolean isWhite = username.equalsIgnoreCase(whiteUsername);
        boolean isBlack = !isWhite && username.equalsIgnoreCase(blackUsername);
        if (!isWhite && !isBlack) return false;

        if (isWhite) {
            removeSession(whiteSession);
            whiteSession = newSession;
        } else {
            removeSession(blackSession);
            blackSession = newSession;
        }
        sessions.add(newSession);
        return true;
    }

    public void removeSession(WebSocketSession session) {
        if (session == null) return;
        sessions.removeIf(s -> sameSession(s, session));
    }

    public boolean isRoomActive() {
        return (whiteSession != null && whiteSession.isOpen()) || (blackSession != null && blackSession.isOpen());
    }

    public char getColorForUsername(String username) {
        if (username.equalsIgnoreCase(whiteUsername)) return 'W';
        if (username.equalsIgnoreCase(blackUsername)) return 'B';
        return '-';
    }

    public String usernameFor(WebSocketSession session) {
        if (sameSession(session, whiteSession)) return whiteUsername;
        if (sameSession(session, blackSession)) return blackUsername;
        return null;
    }

    public String opponentUsernameFor(WebSocketSession session) {
        if (sameSession(session, whiteSession)) return blackUsername;
        if (sameSession(session, blackSession)) return whiteUsername;
        return null;
    }

    public boolean isSpectator(WebSocketSession session) {
        if (session == null) return false;
        return !sameSession(session, whiteSession) && !sameSession(session, blackSession);
    }

    /** Compare by id: the same connection may arrive as a different NATS adapter instance. */
    private boolean sameSession(WebSocketSession a, WebSocketSession b) {
        if (a == null || b == null) return false;
        return Objects.equals(a.getId(), b.getId());
    }

    public boolean isStarted() { return started; }
    public String getWhiteUsername() { return whiteUsername; }
    public String getBlackUsername() { return blackUsername; }
    public List<WebSocketSession> getSessions() { return sessions; }
}

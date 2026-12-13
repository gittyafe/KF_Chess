package org.example.bus;

public final class GameServerEvents {

    private GameServerEvents() {}

    public static final String BOARD_UPDATE_RECEIVED = "BOARD_UPDATE_RECEIVED";
    public static final String MOVE_LOGGED = "MOVE_LOGGED";
    public static final String PIECE_CAPTURED = "PIECE_CAPTURED";
    public static final String GAME_STARTED = "GAME_STARTED";
    public static final String GAME_OVER = "GAME_OVER";
    public static final String BOARD_UPDATE = "BOARD_UPDATE";

    public static final String LOGIN_SUCCESS = "LOGIN_SUCCESS";
    public static final String LOGIN_REJECTED = "LOGIN_REJECTED";
    public static final String RECONNECT_ACCEPTED = "RECONNECT_ACCEPTED";
    public static final String RECONNECT_REJECTED = "RECONNECT_REJECTED";
    public static final String DISCONNECT_COUNTDOWN = "DISCONNECT_COUNTDOWN";
    public static final String DISCONNECT_CANCELLED = "DISCONNECT_CANCELLED";

    public static final String JOIN_ACCEPTED = "JOIN_ACCEPTED";
    public static final String JOIN_REJECTED = "JOIN_REJECTED";
    public static final String CREATE_ACCEPTED = "CREATE_ACCEPTED";
    public static final String CREATE_REJECTED = "CREATE_REJECTED";
    public static final String MATCHMAKING_STARTED = "MATCHMAKING_STARTED";
    public static final String MATCHMAKING_TIMEOUT = "MATCHMAKING_TIMEOUT";
    public static final String MATCHMAKING_CANCELLED = "MATCHMAKING_CANCELLED";
    public static final String MATCH_FOUND = "MATCH_FOUND";

    public static final String FRAME_READY = "FRAME_READY";
}

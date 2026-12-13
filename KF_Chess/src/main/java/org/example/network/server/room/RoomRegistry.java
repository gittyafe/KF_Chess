package org.example.network.server.room;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.example.database.RedisManager;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.params.SetParams;

import java.net.InetAddress;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class RoomRegistry {

    private final Map<String, GameRoom> rooms = new ConcurrentHashMap<>();

    private final Map<String, GameRoom> usernameToRoom = new ConcurrentHashMap<>();

    private final Map<String, GameRoom> sessionIdToRoom = new ConcurrentHashMap<>();
    private final Map<String, PlayerInfo> sessionIdToPlayer = new ConcurrentHashMap<>();

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String SESSION_KEY_PREFIX = "kfchess:session:";
    private static final int SESSION_TTL_SECONDS = 6 * 60 * 60;

    private static final String ROOM_OWNER_KEY_PREFIX = "kfchess:room-owner:";
    // Safety-net TTL so a crashed shard's room claims expire on their own.
    private static final int ROOM_OWNER_TTL_SECONDS = 60 * 60;

    private static final String SHARD_ID = System.getenv().getOrDefault("SHARD_ID", generateShardId());

    private static String generateShardId() {
        try {
            return InetAddress.getLocalHost().getHostName() + "-" + UUID.randomUUID().toString().substring(0, 8);
        } catch (Exception e) {
            return "shard-" + UUID.randomUUID();
        }
    }

    public static String getShardId() {
        return SHARD_ID;
    }

    /** Not a record: Jackson needs a no-arg constructor and public fields here. */
    private static class SessionRecord {
        public String username;
        public char color;
        public String roomId;

        @SuppressWarnings("unused")
        public SessionRecord() {
        }

        public SessionRecord(String username, char color, String roomId) {
            this.username = username;
            this.color = color;
            this.roomId = roomId;
        }
    }

    public GameRoom getRoom(String roomId) {
        return rooms.get(roomId);
    }

    public GameRoom tryCreateRoom(String roomId) {
        if (rooms.containsKey(roomId)) {
            return null;
        }
        if (!claimOwnership(roomId)) {
            log.info("[ROOM REGISTRY] Room [{}] is already owned (by shard [{}]); refusing to create a duplicate.",
                    roomId, getOwningShardId(roomId));
            return null;
        }

        GameRoom room = new GameRoom(roomId);
        if (rooms.putIfAbsent(roomId, room) != null) {
            releaseOwnership(roomId);
            return null;
        }
        wireCleanupOnEnd(room);
        return room;
    }

    public synchronized GameRoom getOrCreateRoom(String roomId) {
        GameRoom existing = rooms.get(roomId);
        if (existing != null) {
            return existing;
        }

        if (!claimOwnership(roomId)) {
            log.warn("[ROOM REGISTRY] Room [{}] is owned by shard [{}], not this one ([{}]). Cross-shard join " +
                    "forwarding isn't implemented yet, so this process will create its own local room anyway -- " +
                    "players matched into this roomId across shards may end up in two different game instances. " +
                    "See RoomRegistry class docs.", roomId, getOwningShardId(roomId), SHARD_ID);
        }

        GameRoom room = new GameRoom(roomId);
        rooms.put(roomId, room);
        wireCleanupOnEnd(room);
        return room;
    }

    private void wireCleanupOnEnd(GameRoom room) {
        room.setOnEnded(() -> {
            rooms.remove(room.getRoomId());
            usernameToRoom.entrySet().removeIf(e -> e.getValue() == room);
            releaseOwnership(room.getRoomId());
        });
    }

    public GameRoom getActiveRoomForUsername(String username) {
        GameRoom room = usernameToRoom.get(username);
        return (room == null || room.isEnded()) ? null : room;
    }

    public void bindParticipant(WebSocketSession session, String username, GameRoom room, char color) {
        String sessionId = session.getId();
        sessionIdToPlayer.put(sessionId, new PlayerInfo(username, color));
        sessionIdToRoom.put(sessionId, room);
        usernameToRoom.put(username, room);
        mirrorToRedis(sessionId, username, color, room.getRoomId());
    }

    public void bindSpectator(WebSocketSession session, String username, GameRoom room) {
        String sessionId = session.getId();
        sessionIdToPlayer.put(sessionId, new PlayerInfo(username, '-'));
        sessionIdToRoom.put(sessionId, room);
        mirrorToRedis(sessionId, username, '-', room.getRoomId());
    }

    public void registerPlayerInfo(WebSocketSession session, String username, char color) {
        String sessionId = session.getId();
        sessionIdToPlayer.put(sessionId, new PlayerInfo(username, color));
        mirrorToRedis(sessionId, username, color, null);
    }

    public PlayerInfo getPlayer(WebSocketSession session) {
        return getPlayerBySessionId(session.getId());
    }

    public PlayerInfo getPlayerBySessionId(String sessionId) {
        PlayerInfo local = sessionIdToPlayer.get(sessionId);
        if (local != null) return local;

        SessionRecord record = loadFromRedis(sessionId);
        return record == null ? null : new PlayerInfo(record.username, record.color);
    }

    public GameRoom getRoomForSession(WebSocketSession session) {
        return getRoomForSessionId(session.getId());
    }

    public GameRoom getRoomForSessionId(String sessionId) {
        GameRoom local = sessionIdToRoom.get(sessionId);
        if (local != null) return local;

        SessionRecord record = loadFromRedis(sessionId);
        if (record == null || record.roomId == null) return null;
        return rooms.get(record.roomId);
    }

    public GameRoom dropSession(WebSocketSession session) {
        String sessionId = session.getId();
        sessionIdToPlayer.remove(sessionId);
        removeFromRedis(sessionId);
        return sessionIdToRoom.remove(sessionId);
    }

    public void unregisterRoomIfAbandoned(GameRoom room) {
        rooms.remove(room.getRoomId());
        usernameToRoom.entrySet().removeIf(e -> e.getValue() == room);
        releaseOwnership(room.getRoomId());
    }

    public String getOwningShardId(String roomId) {
        try (Jedis jedis = RedisManager.getResource()) {
            return jedis.get(ROOM_OWNER_KEY_PREFIX + roomId);
        } catch (Exception e) {
            log.warn("[ROOM REGISTRY] Failed to read owner of room {} from Redis: {}", roomId, e.getMessage());
            return null;
        }
    }

    public boolean isLocallyOwned(String roomId) {
        return SHARD_ID.equals(getOwningShardId(roomId));
    }

    private boolean claimOwnership(String roomId) {
        try (Jedis jedis = RedisManager.getResource()) {
            SetParams params = SetParams.setParams().nx().ex(ROOM_OWNER_TTL_SECONDS);
            String result = jedis.set(ROOM_OWNER_KEY_PREFIX + roomId, SHARD_ID, params);
            return "OK".equals(result);
        } catch (Exception e) {
            log.warn("[ROOM REGISTRY] Failed to claim ownership of room {} in Redis -- proceeding as sole " +
                    "owner (Redis unavailable: multi-shard coordination degrades to single-shard behavior): {}",
                    roomId, e.getMessage());
            return true; // Fail open: do not block room creation while Redis is unavailable.
        }
    }

    private void releaseOwnership(String roomId) {
        try (Jedis jedis = RedisManager.getResource()) {
            jedis.del(ROOM_OWNER_KEY_PREFIX + roomId);
        } catch (Exception e) {
            log.warn("[ROOM REGISTRY] Failed to release ownership of room {} in Redis (will self-heal via TTL): {}",
                    roomId, e.getMessage());
        }
    }

    private void mirrorToRedis(String sessionId, String username, char color, String roomId) {
        try (Jedis jedis = RedisManager.getResource()) {
            SessionRecord record = new SessionRecord(username, color, roomId);
            jedis.setex(SESSION_KEY_PREFIX + sessionId, SESSION_TTL_SECONDS, objectMapper.writeValueAsString(record));
        } catch (Exception e) {
            log.warn("[ROOM REGISTRY] Failed to mirror session {} to Redis -- cross-shard lookups for it " +
                    "(e.g. routing that player's moves) may fail until it's re-bound: {}", sessionId, e.getMessage());
        }
    }

    private SessionRecord loadFromRedis(String sessionId) {
        try (Jedis jedis = RedisManager.getResource()) {
            String json = jedis.get(SESSION_KEY_PREFIX + sessionId);
            return json == null ? null : objectMapper.readValue(json, SessionRecord.class);
        } catch (Exception e) {
            log.warn("[ROOM REGISTRY] Failed to load session {} from Redis: {}", sessionId, e.getMessage());
            return null;
        }
    }

    private void removeFromRedis(String sessionId) {
        try (Jedis jedis = RedisManager.getResource()) {
            jedis.del(SESSION_KEY_PREFIX + sessionId);
        } catch (Exception e) {
            log.warn("[ROOM REGISTRY] Failed to remove session {} from Redis: {}", sessionId, e.getMessage());
        }
    }
}

package network.server;

import org.example.database.RedisManager;
import org.example.network.nats.NatsBridge;
import org.mockito.MockedStatic;
import org.springframework.web.socket.WebSocketSession;
import redis.clients.jedis.exceptions.JedisConnectionException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * Shared helpers for the server-side tests.
 *
 * <p>Server code identifies sessions by {@code getId()} (sessions arriving
 * over NATS are a fresh {@code NatsWebSocketSessionAdapter} every time), so
 * every mocked session needs a real, distinct id.
 *
 * <p>{@link StubbedInfrastructure} replaces {@link NatsBridge} and
 * {@link RedisManager} for the calling thread, so tests never touch a real
 * NATS/Redis, record what would have been published, and can push messages
 * into whatever handlers the code under test subscribed.
 */
final class ServerTestSupport {

    private ServerTestSupport() {
    }

    static WebSocketSession session(String id) {
        WebSocketSession session = mock(WebSocketSession.class);
        Map<String, Object> attributes = new HashMap<>();
        when(session.getId()).thenReturn(id);
        when(session.isOpen()).thenReturn(true);
        when(session.getAttributes()).thenReturn(attributes);
        return session;
    }

    /** Polls until {@code condition} holds -- for work GameRoom schedules on its own thread. */
    static void awaitTrue(BooleanSupplier condition, String message) {
        long deadline = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) return;
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        fail(message);
    }

    record Published(String subject, String payload) {
    }

    static final class StubbedInfrastructure implements AutoCloseable {

        private final MockedStatic<NatsBridge> nats = mockStatic(NatsBridge.class);
        private final MockedStatic<RedisManager> redis = mockStatic(RedisManager.class);
        private final List<Published> published = new CopyOnWriteArrayList<>();
        private final Map<String, BiConsumer<String, String>> subscriptions = new ConcurrentHashMap<>();

        StubbedInfrastructure() {
            nats.when(() -> NatsBridge.publish(anyString(), anyString())).thenAnswer(inv -> {
                published.add(new Published(inv.getArgument(0), inv.getArgument(1)));
                return null;
            });
            nats.when(() -> NatsBridge.subscribe(anyString(), any())).thenAnswer(inv -> {
                subscriptions.put(inv.getArgument(0), inv.getArgument(1));
                return null;
            });
            nats.when(() -> NatsBridge.subscribeQueue(anyString(), anyString(), any())).thenAnswer(inv -> {
                subscriptions.put(inv.getArgument(0), inv.getArgument(2));
                return null;
            });
            // RoomRegistry treats Redis as best-effort and fails open, so an
            // unreachable Redis gives deterministic single-shard behavior.
            redis.when(RedisManager::getResource)
                    .thenThrow(new JedisConnectionException("Redis is stubbed out in tests"));
        }

        /** Payloads published to exactly {@code subject}, in publish order. */
        List<String> payloadsTo(String subject) {
            return published.stream()
                    .filter(p -> p.subject().equals(subject))
                    .map(Published::payload)
                    .toList();
        }

        List<Published> published() {
            return published;
        }

        /** Delivers a message to the handler subscribed under {@code subscribedSubject} (e.g. "auth.requests.*"). */
        void deliver(String subscribedSubject, String actualSubject, String payload) {
            BiConsumer<String, String> handler = subscriptions.get(subscribedSubject);
            if (handler == null) {
                fail("Nothing subscribed to " + subscribedSubject + "; subscriptions: " + subscriptions.keySet());
            }
            handler.accept(actualSubject, payload);
        }

        @Override
        public void close() {
            redis.close();
            nats.close();
        }
    }
}

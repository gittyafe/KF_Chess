package org.example.network.nats;

import io.nats.client.Connection;
import io.nats.client.ConnectionListener;
import io.nats.client.Nats;
import io.nats.client.Options;
import io.nats.client.Dispatcher;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.BiConsumer;

@Slf4j
public class NatsBridge {

    private static final String NATS_URL = System.getenv().getOrDefault("NATS_URL", "nats://localhost:4222");

    /** How long the first connection attempt keeps retrying, e.g. while the NATS container is still starting. */
    private static final Duration STARTUP_RETRY_WINDOW = Duration.ofSeconds(
            Long.parseLong(System.getenv().getOrDefault("NATS_STARTUP_RETRY_SECONDS", "0")));
    private static final Duration STARTUP_RETRY_DELAY = Duration.ofSeconds(1);

    private static volatile Connection nc;
    private static boolean startupAttempted;

    private NatsBridge() {
    }

    public static void init() {
        ensureInitialized();
    }

    private static Connection ensureInitialized() {
        Connection connection = nc;
        if (connection != null) {
            return connection;
        }
        synchronized (NatsBridge.class) {
            if (nc == null) {
                connect();
            }
            return nc;
        }
    }

    private static void connect() {
        Options options = new Options.Builder()
                .server(NATS_URL)
                .maxReconnects(-1)
                .reconnectWait(Duration.ofSeconds(1))
                .connectionListener(NatsBridge::onConnectionEvent)
                .build();
        long deadline = startupAttempted ? 0 : System.nanoTime() + STARTUP_RETRY_WINDOW.toNanos();
        startupAttempted = true;
        try {
            while (true) {
                try {
                    nc = Nats.connect(options);
                    log.info("[NATS] Connected successfully to {}", NATS_URL);
                    return;
                } catch (IOException e) {
                    if (System.nanoTime() >= deadline) {
                        log.error("[NATS ERROR] Failed to connect to NATS at {}. Publish/subscribe calls will keep " +
                                "retrying this connection lazily on every call until it succeeds.", NATS_URL, e);
                        return;
                    }
                    log.warn("[NATS] {} is not reachable yet, retrying...", NATS_URL);
                    Thread.sleep(STARTUP_RETRY_DELAY.toMillis());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void onConnectionEvent(Connection connection, ConnectionListener.Events type) {
        if (connection != nc) return;
        switch (type) {
            case DISCONNECTED -> log.warn("[NATS] Disconnected from {} -- will keep retrying.", NATS_URL);
            case RECONNECTED -> log.info("[NATS] Reconnected to {}", NATS_URL);
            case CLOSED -> log.error("[NATS] Connection permanently closed (gave up reconnecting).");
            default -> { }
        }
    }

    public static boolean isConnected() {
        Connection connection = nc;
        return connection != null && connection.getStatus() == Connection.Status.CONNECTED;
    }

    public static void publish(String subject, String message) {
        Connection connection = ensureInitialized();
        if (connection == null) {
            log.error("[NATS] Dropped publish to '{}': no connection could be established.", subject);
            return;
        }
        connection.publish(subject, message.getBytes(StandardCharsets.UTF_8));
    }

    /** Every subscriber receives every message. */
    public static void subscribe(String subject, BiConsumer<String, String> handler) {
        subscribeInternal(subject, null, handler);
    }

    /** Each message is delivered to only one member of the queue group. */
    public static void subscribeQueue(String subject, String queueGroup, BiConsumer<String, String> handler) {
        subscribeInternal(subject, queueGroup, handler);
    }

    private static void subscribeInternal(String subject, String queueGroup, BiConsumer<String, String> handler) {
        Connection connection = ensureInitialized();
        if (connection == null) {
            log.error("[NATS] Cannot subscribe to '{}': no connection could be established.", subject);
            return;
        }
        Dispatcher dispatcher = connection.createDispatcher((msg) -> {
            String messageText = new String(msg.getData(), StandardCharsets.UTF_8);
            try {
                handler.accept(msg.getSubject(), messageText);
            } catch (Exception e) {
                log.error("[NATS] Handler threw while processing subject '{}': {}", msg.getSubject(), e.getMessage(), e);
            }
        });
        if (queueGroup != null) {
            dispatcher.subscribe(subject, queueGroup);
        } else {
            dispatcher.subscribe(subject);
        }
    }

    public static synchronized void shutdown() {
        Connection connection = nc;
        if (connection != null) {
            try {
                connection.close();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                nc = null;
            }
        }
    }
}
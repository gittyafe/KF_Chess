package org.example.network.client;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Slf4j
final class ReconnectManager {

    private static final int RETRY_DELAY_SECONDS = 2;
    private static final int MAX_ATTEMPTS = 10;

    private final Supplier<Boolean> isSocketOpen;
    private final Supplier<CompletableFuture<Void>> connectAttempt;
    private final Runnable onGiveUp;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "chess-reconnect");
        t.setDaemon(true);
        return t;
    });

    private volatile boolean hasLoggedInBefore = false;
    private volatile boolean reconnecting = false;

    ReconnectManager(Supplier<Boolean> isSocketOpen,
                      Supplier<CompletableFuture<Void>> connectAttempt,
                      Runnable onGiveUp) {
        this.isSocketOpen = isSocketOpen;
        this.connectAttempt = connectAttempt;
        this.onGiveUp = onGiveUp;
    }

    void markLoggedIn() {
        hasLoggedInBefore = true;
    }

    boolean hasLoggedInBefore() {
        return hasLoggedInBefore;
    }

    void reset() {
        reconnecting = false;
    }

    /** Safe to call from both onClose and onError; a retry loop already running is not rescheduled. */
    synchronized void onDisconnected(boolean hasCredentials) {
        if (hasLoggedInBefore && hasCredentials && !reconnecting) {
            reconnecting = true;
            scheduleAttempt(1);
        }
    }

    private void scheduleAttempt(int attempt) {
        if (attempt > MAX_ATTEMPTS) {
            log.error("[CLIENT ERROR] Giving up reconnecting after {} attempts.", MAX_ATTEMPTS);
            reconnecting = false;
            onGiveUp.run();
            return;
        }
        scheduler.schedule(() -> {
            log.info("[CLIENT OUT] Reconnect attempt {} of {}", attempt, MAX_ATTEMPTS);
            if (isSocketOpen.get()) {
                reconnecting = false;
                return;
            }
            try {
                connectAttempt.get().exceptionally(ex -> {
                    scheduleAttempt(attempt + 1);
                    return null;
                });
            } catch (Exception e) {
                scheduleAttempt(attempt + 1);
            }
        }, RETRY_DELAY_SECONDS, TimeUnit.SECONDS);
    }
}

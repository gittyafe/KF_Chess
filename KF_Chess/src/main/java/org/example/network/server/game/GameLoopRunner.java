package org.example.network.server.game;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@Slf4j
public class GameLoopRunner {

    public static final long TICK_MS = 30;

    private final ScheduledExecutorService scheduler;
    private final Runnable onTick;
    private volatile ScheduledFuture<?> loopHandle;

    public GameLoopRunner(ScheduledExecutorService scheduler, Runnable onTick) {
        this.scheduler = scheduler;
        this.onTick = onTick;
    }

    public synchronized void start(String roomId) {
        if (scheduler.isShutdown() || (loopHandle != null && !loopHandle.isDone())) return;

        log.info("[SERVER OUT] Room [{}] Game Loop Started!", roomId);
        loopHandle = scheduler.scheduleAtFixedRate(() -> {
            try {
                onTick.run();
            } catch (Exception e) {
                log.error("[SERVER ERROR] Error in room loop [{}]: {}", roomId, e.getMessage(), e);
            }
        }, 0, TICK_MS, TimeUnit.MILLISECONDS);
    }

    public synchronized void stop(String roomId) {
        if (loopHandle != null) {
            loopHandle.cancel(false);
            log.info("[SERVER OUT] Room [{}] Game Loop Ended!", roomId);
        }
    }
}

package org.example.network.server.game;

import lombok.extern.slf4j.Slf4j;
import org.example.network.server.room.RoomMessenger;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

@Slf4j
public class DisconnectCountdownManager {

    private static final int GRACE_PERIOD_SECONDS = 20;

    private final ScheduledExecutorService scheduler;
    private final RoomMessenger messenger;
    private final BiConsumer<String, String> onTimeout;

    private volatile ScheduledFuture<?> timerHandle;

    public DisconnectCountdownManager(ScheduledExecutorService scheduler, RoomMessenger messenger,
                                       BiConsumer<String, String> onTimeout) {
        this.scheduler = scheduler;
        this.messenger = messenger;
        this.onTimeout = onTimeout;
    }

    public synchronized void startCountdown(String winner, String loser) {
        if (timerHandle != null && !timerHandle.isDone()) {
            timerHandle.cancel(false);
        }

        messenger.broadcastDisconnectCountdown(GRACE_PERIOD_SECONDS, winner);
        timerHandle = scheduler.schedule(() -> {
            log.info("[SERVER OUT] Player timed out. Winner: {}", winner);
            onTimeout.accept(winner, loser);
        }, GRACE_PERIOD_SECONDS, TimeUnit.SECONDS);
    }

    public synchronized void cancel() {
        if (timerHandle != null && !timerHandle.isDone()) {
            timerHandle.cancel(false);
            messenger.broadcastDisconnectCancelled();
        }
    }
}

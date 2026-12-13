package org.example.bus;

import org.example.view.GameFrameComposer;
import org.example.view.GameWindow;
import org.example.view.Img;

import java.util.function.Consumer;

public class GameWindowBusBridge {

    private final Consumer<Object> onFrameReady;
    private final Consumer<Object> onGameOver;

    public GameWindowBusBridge(GameWindow window, GameFrameComposer composer) {
        this.onFrameReady = data -> {
            Img frame = (Img) data;
            window.updateBoardOffsets(composer.getBoardX(), composer.getBoardY());
            window.updateFrame(frame);
        };

        // Detach on game over so the bus does not keep the finished window alive.
        this.onGameOver = data -> shutdown();

        GameEventBus.getInstance().subscribe(GameServerEvents.FRAME_READY, onFrameReady);
        GameEventBus.getInstance().subscribe(GameServerEvents.GAME_OVER, onGameOver);
    }

    public void shutdown() {
        GameEventBus.getInstance().unsubscribe(GameServerEvents.FRAME_READY, onFrameReady);
        GameEventBus.getInstance().unsubscribe(GameServerEvents.GAME_OVER, onGameOver);
    }
}
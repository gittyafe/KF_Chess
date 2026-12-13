package org.example.view;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Reads a per-state {@code config.json} file (frame rate, loop flag, speed,
 * next-state-when-finished, duration) into an {@link AnimationConfig}.
 */
public class ConfigParser {
    private static final Logger LOGGER = Logger.getLogger(ConfigParser.class.getName());

    public static void parseJson(String path, AnimationConfig config) {
        String content;
        URL url = ResourceLocator.find(path);
        if (url == null) return;
        try (InputStream in = url.openStream()) {
            content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return;
        }

        Map<String, Object> json;
        try {
            json = MiniJson.parseObject(content);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "Malformed animation config at " + path + " - using defaults", e);
            return;
        }

        // Handle nested structure: physics { speed_m_per_sec, next_state_when_finished }
        Object physicsObj = json.get("physics");
        if (physicsObj instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> physics = (Map<String, Object>) physicsObj;
            readDouble(physics, "speed_m_per_sec").ifPresent(config::setSpeedMPerSec);
            readString(physics, "next_state_when_finished").ifPresent(config::setNextStateWhenFinished);
        }

        // Handle nested structure: graphics { frames_per_sec, is_loop, duration_ms }
        Object graphicsObj = json.get("graphics");
        if (graphicsObj instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> graphics = (Map<String, Object>) graphicsObj;
            readInt(graphics, "frames_per_sec").ifPresent(fps -> {
                if (fps > 0) config.setFrameDuration(1000 / fps);
            });
            readBoolean(graphics, "is_loop").ifPresent(config::setLoop);
            readLong(graphics, "duration_ms").ifPresent(config::setDurationMs);
        }

        // Also support flat structure for backward compatibility
        readDouble(json, "speed_m_per_sec").ifPresent(config::setSpeedMPerSec);
        readString(json, "next_state_when_finished").ifPresent(config::setNextStateWhenFinished);
        readInt(json, "frames_per_sec").ifPresent(fps -> {
            if (fps > 0) config.setFrameDuration(1000 / fps);
        });
        readBoolean(json, "is_loop").ifPresent(config::setLoop);
        readLong(json, "duration_ms").ifPresent(config::setDurationMs);
    }

    private static java.util.Optional<Double> readDouble(Map<String, Object> json, String key) {
        Object v = json.get(key);
        return v instanceof Number n ? java.util.Optional.of(n.doubleValue()) : java.util.Optional.empty();
    }

    private static java.util.Optional<Integer> readInt(Map<String, Object> json, String key) {
        Object v = json.get(key);
        return v instanceof Number n ? java.util.Optional.of(n.intValue()) : java.util.Optional.empty();
    }

    private static java.util.Optional<Long> readLong(Map<String, Object> json, String key) {
        Object v = json.get(key);
        return v instanceof Number n ? java.util.Optional.of(n.longValue()) : java.util.Optional.empty();
    }

    private static java.util.Optional<String> readString(Map<String, Object> json, String key) {
        Object v = json.get(key);
        return v instanceof String s ? java.util.Optional.of(s) : java.util.Optional.empty();
    }

    private static java.util.Optional<Boolean> readBoolean(Map<String, Object> json, String key) {
        Object v = json.get(key);
        return v instanceof Boolean b ? java.util.Optional.of(b) : java.util.Optional.empty();
    }
}

package org.example.view;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.net.URL;
import java.util.EnumMap;
import java.util.Map;

/** Plays a .wav from the classpath, or a generated beep when the file is missing. */
public class SoundManager {

    public enum Sound {
        GAME_START("/sounds/game_start.wav", 660, 140),
        PIECE_CAPTURED("/sounds/capture.wav", 220, 90),
        GAME_OVER("/sounds/game_over.wav", 440, 500);

        final String resourcePath;
        final int placeholderFrequencyHz;
        final int placeholderDurationMs;

        Sound(String resourcePath, int placeholderFrequencyHz, int placeholderDurationMs) {
            this.resourcePath = resourcePath;
            this.placeholderFrequencyHz = placeholderFrequencyHz;
            this.placeholderDurationMs = placeholderDurationMs;
        }
    }

    private static final Map<Sound, Clip> clips = new EnumMap<>(Sound.class);
    private static volatile boolean muted = false;

    static {
        for (Sound sound : Sound.values()) {
            try {
                clips.put(sound, loadClip(sound));
            } catch (Exception e) {
                System.err.println("Could not prepare sound for " + sound + ": " + e.getMessage());
            }
        }
    }

    private static Clip loadClip(Sound sound) throws Exception {
        URL url = SoundManager.class.getResource(sound.resourcePath);
        AudioInputStream audioIn = (url != null)
                ? AudioSystem.getAudioInputStream(url)
                : generatePlaceholderTone(sound.placeholderFrequencyHz, sound.placeholderDurationMs);

        Clip clip = AudioSystem.getClip();
        clip.open(audioIn);
        return clip;
    }

    private static AudioInputStream generatePlaceholderTone(int frequencyHz, int durationMs) {
        float sampleRate = 44100f;
        int numSamples = (int) (sampleRate * durationMs / 1000.0);
        byte[] buffer = new byte[numSamples * 2];

        for (int i = 0; i < numSamples; i++) {
            // Fade out the last 20% to avoid an audible click.
            double fade = Math.min(1.0, (numSamples - i) / (numSamples * 0.2));
            double angle = 2.0 * Math.PI * i * frequencyHz / sampleRate;
            short sample = (short) (Math.sin(angle) * Short.MAX_VALUE * 0.5 * fade);
            buffer[i * 2] = (byte) (sample & 0xFF);
            buffer[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }

        AudioFormat format = new AudioFormat(sampleRate, 16, 1, true, false);
        return new AudioInputStream(new ByteArrayInputStream(buffer), format, numSamples);
    }

    public static void play(Sound sound) {
        if (muted) return;
        Clip clip = clips.get(sound);
        if (clip == null) return;

        synchronized (clip) {
            clip.stop();
            clip.setFramePosition(0);
            clip.start();
        }
    }

    public static void setMuted(boolean value) {
        muted = value;
    }

    public static boolean isMuted() {
        return muted;
    }
}

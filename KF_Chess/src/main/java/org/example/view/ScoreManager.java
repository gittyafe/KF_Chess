package org.example.view;

import java.util.ArrayList;
import java.util.List;

import org.example.engines.CaptureListener;

public class ScoreManager implements CaptureListener {
    private final List<Character> capturedByWhite = new ArrayList<>();
    private final List<Character> capturedByBlack = new ArrayList<>();

    public synchronized List<Character> getCapturedByWhite() {
        return List.copyOf(capturedByWhite);
    }

    public synchronized List<Character> getCapturedByBlack() {
        return List.copyOf(capturedByBlack);
    }

    @Override
    public synchronized void onPieceCaptured(char capturedType, char capturingColor) {
        char type = Character.toUpperCase(capturedType);
        char color = Character.toLowerCase(capturingColor);
        if (color == 'w') {
            capturedByWhite.add(type);
        } else if (color == 'b') {
            capturedByBlack.add(type);
        }
    }
}

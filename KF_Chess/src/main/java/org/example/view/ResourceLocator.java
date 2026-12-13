package org.example.view;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;

/**
 * Finds a bundled resource (image, sound, config) by its classpath path, e.g. {@code /pieces/PW/states/idle/config.json}.
 * Works both from the IDE and from a packaged jar / installer. Falls back to a plain file path
 * so callers that pass a filesystem path (e.g. tests) keep working.
 */
public final class ResourceLocator {

    private ResourceLocator() {
    }

    /** @return a URL for the resource, or {@code null} if it does not exist. */
    public static URL find(String path) {
        String classpathPath = path.startsWith("/") ? path : "/" + path;
        URL url = ResourceLocator.class.getResource(classpathPath);
        if (url != null) return url;

        File file = new File(path);
        if (!file.exists()) return null;
        try {
            return file.toURI().toURL();
        } catch (MalformedURLException e) {
            return null;
        }
    }

    public static boolean exists(String path) {
        return find(path) != null;
    }
}

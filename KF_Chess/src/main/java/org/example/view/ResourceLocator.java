package org.example.view;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;

/** Finds a bundled resource on the classpath, falling back to a filesystem path. */
public final class ResourceLocator {

    private ResourceLocator() {
    }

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

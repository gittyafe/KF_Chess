package org.example.network.client;

import java.util.prefs.Preferences;

public final class ServerAddress {

    public static final String DEFAULT = "upheld-backup-seclusion.ngrok-free.dev";
    public static final String LOCAL = "localhost:8080";
    private static final String ENDPOINT_PATH = "/chess";
    private static final String PREF_KEY = "lastServerAddress";

    private ServerAddress() {
    }

    public static String toWebSocketUrl(String input) {
        String address = (input == null || input.isBlank()) ? LOCAL : input.trim();

        String scheme;
        String rest;
        int schemeEnd = address.indexOf("://");
        if (schemeEnd >= 0) {
            scheme = switch (address.substring(0, schemeEnd).toLowerCase()) {
                case "https", "wss" -> "wss";
                case "http", "ws" -> "ws";
                default -> throw new IllegalArgumentException("Unsupported server address: " + input);
            };
            rest = address.substring(schemeEnd + 3);
        } else {
            rest = address;
            scheme = isLocal(hostOf(rest)) ? "ws" : "wss";
        }

        while (rest.endsWith("/")) {
            rest = rest.substring(0, rest.length() - 1);
        }
        if (rest.isEmpty()) {
            throw new IllegalArgumentException("Unsupported server address: " + input);
        }
        if (!rest.contains("/")) {
            rest += ENDPOINT_PATH;
        }
        return scheme + "://" + rest;
    }

    public static String loadLast() {
        return prefs().get(PREF_KEY, DEFAULT);
    }

    public static void save(String address) {
        if (address != null && !address.isBlank()) {
            prefs().put(PREF_KEY, address.trim());
        }
    }

    private static String hostOf(String hostPortPath) {
        String hostPort = hostPortPath.split("/", 2)[0];
        int colon = hostPort.indexOf(':');
        return colon >= 0 ? hostPort.substring(0, colon) : hostPort;
    }

    /** Local and LAN addresses use plain ws://; anything else is assumed to be behind TLS. */
    private static boolean isLocal(String host) {
        return host.equalsIgnoreCase("localhost")
                || host.matches("\\d{1,3}(\\.\\d{1,3}){3}");
    }

    private static Preferences prefs() {
        return Preferences.userNodeForPackage(ServerAddress.class);
    }
}

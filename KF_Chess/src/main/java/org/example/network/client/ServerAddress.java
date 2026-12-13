package org.example.network.client;

public final class ServerAddress {

    public static final String DEFAULT = "upheld-backup-seclusion.ngrok-free.dev";
    public static final String LOCAL = "localhost:8080";
    private static final String ENDPOINT_PATH = "/chess";
    private static final String OVERRIDE_PROPERTY = "kf.server";
    private static final String OVERRIDE_ENV = "KF_SERVER";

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

    /** The game server, unless overridden with -Dkf.server=... or the KF_SERVER environment variable. */
    public static String configured() {
        String override = System.getProperty(OVERRIDE_PROPERTY);
        if (override == null || override.isBlank()) {
            override = System.getenv(OVERRIDE_ENV);
        }
        return (override == null || override.isBlank()) ? DEFAULT : override.trim();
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
}

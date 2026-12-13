package network.client;

import org.example.network.client.ServerAddress;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ServerAddressTest {

    @Test
    void blankInputFallsBackToLocalServer() {
        assertEquals("ws://localhost:8080/chess", ServerAddress.toWebSocketUrl("  "));
        assertEquals("ws://localhost:8080/chess", ServerAddress.toWebSocketUrl(null));
    }

    @Test
    void publicHostWithoutSchemeUsesSecureWebSocket() {
        assertEquals("wss://abc-def.trycloudflare.com/chess",
                ServerAddress.toWebSocketUrl("abc-def.trycloudflare.com"));
    }

    @Test
    void localAndLanHostsUsePlainWebSocket() {
        assertEquals("ws://localhost:8080/chess", ServerAddress.toWebSocketUrl("localhost:8080"));
        assertEquals("ws://192.168.1.20:8080/chess", ServerAddress.toWebSocketUrl("192.168.1.20:8080"));
    }

    @Test
    void httpSchemesAreMappedToWebSocketSchemes() {
        assertEquals("wss://abc.trycloudflare.com/chess", ServerAddress.toWebSocketUrl("https://abc.trycloudflare.com/"));
        assertEquals("ws://localhost:8080/chess", ServerAddress.toWebSocketUrl("http://localhost:8080"));
    }

    @Test
    void explicitWebSocketUrlIsKeptAsIs() {
        assertEquals("wss://example.com/chess", ServerAddress.toWebSocketUrl("wss://example.com/chess"));
    }

    @Test
    void configuredServerCanBeOverriddenForDevelopment() {
        System.setProperty("kf.server", " localhost:8080 ");
        try {
            assertEquals("localhost:8080", ServerAddress.configured());
        } finally {
            System.clearProperty("kf.server");
        }
    }

    @Test
    void defaultAddressIsTheNgrokTunnel() {
        assertEquals("wss://upheld-backup-seclusion.ngrok-free.dev/chess",
                ServerAddress.toWebSocketUrl(ServerAddress.DEFAULT));
    }

    @Test
    void unsupportedSchemeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ServerAddress.toWebSocketUrl("ftp://example.com"));
    }
}

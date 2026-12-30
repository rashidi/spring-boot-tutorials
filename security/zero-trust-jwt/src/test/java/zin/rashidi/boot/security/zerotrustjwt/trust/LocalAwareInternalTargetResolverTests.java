package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.net.URI;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.server.WebServer;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Given a LocalAwareInternalTargetResolver resolving internal service URIs")
class LocalAwareInternalTargetResolverTests {

    @Test
    @DisplayName("When a remote URI with an explicit port is provided, Then the resolver returns the configured URI unchanged")
    void returnsExplicitRemoteUriUnchanged() {
        var resolver = new LocalAwareInternalTargetResolver();

        var resolved = resolver.resolve("http://ledger-service:8081");

        assertThat(resolved).isEqualTo(URI.create("http://ledger-service:8081"));
    }

    @Test
    @DisplayName("When a port-0 local URI is provided after WebServerInitializedEvent, Then the resolver binds the active server port")
    void resolvesEphemeralPortFromWebServerEvent() {
        var resolver = new LocalAwareInternalTargetResolver();
        resolver.onApplicationEvent(new StubWebServerInitializedEvent(9443));

        var resolved = resolver.resolve("http://localhost:0/.well-known/jwks.json");

        assertThat(resolved).isEqualTo(URI.create("http://localhost:9443/.well-known/jwks.json"));
    }

    private static final class StubWebServerInitializedEvent extends WebServerInitializedEvent {

        StubWebServerInitializedEvent(int port) {
            super(new StubWebServer(port));
        }

        @Override
        public WebServerApplicationContext getApplicationContext() {
            return null;
        }

    }

    private record StubWebServer(int port) implements WebServer {

        @Override
        public void start() {
        }

        @Override
        public void stop() {
        }

        @Override
        public int getPort() {
            return port;
        }

    }

}

package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.net.URI;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
class LocalAwareInternalTargetResolver
        implements InternalTargetResolver, ApplicationListener<WebServerInitializedEvent> {

    private final AtomicInteger localPort = new AtomicInteger(0);

    @Override
    public void onApplicationEvent(WebServerInitializedEvent event) {
        localPort.set(event.getWebServer().getPort());
    }

    @Override
    public URI resolve(String configuredUri) {
        var uri = URI.create(configuredUri);
        if (uri.getPort() != 0) {
            return uri;
        }
        return UriComponentsBuilder.fromUri(uri)
                .port(localPort.get())
                .build(true)
                .toUri();
    }

}

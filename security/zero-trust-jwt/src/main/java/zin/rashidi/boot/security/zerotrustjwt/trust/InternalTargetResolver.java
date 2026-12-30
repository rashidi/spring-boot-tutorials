package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.net.URI;

public interface InternalTargetResolver {

    URI resolve(String configuredUri);

}

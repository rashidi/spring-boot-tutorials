package zin.rashidi.boot.security.zerotrustjwt.trust;

public interface InternalJwtIssuer {

    IssuedInternalToken issue(DelegatedTokenRequest request);

}

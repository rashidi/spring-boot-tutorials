package zin.rashidi.boot.security.methodauthorization.access;

import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.method.MethodAuthorizationDeniedHandler;
import org.springframework.stereotype.Component;

@Component
public class MaskTaxIdHandler implements MethodAuthorizationDeniedHandler {

    public static final String MASKED_TAX_ID = "***-**-****";

    @Override
    public Object handleDeniedInvocation(MethodInvocation methodInvocation, AuthorizationResult authorizationResult) {
        return MASKED_TAX_ID;
    }

}

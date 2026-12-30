package zin.rashidi.boot.security.zerotrustjwt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ZeroTrustJwtApplication {

    public static void main(String[] args) {
        SpringApplication.run(ZeroTrustJwtApplication.class, args);
    }

}

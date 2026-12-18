package zin.rashidi.boot.core.cloudgateway;

import org.springframework.boot.SpringApplication;

public class TestCloudGatewayWebMvcApplication {

    public static void main(String[] args) {
        SpringApplication.from(CloudGatewayWebMvcApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }

}

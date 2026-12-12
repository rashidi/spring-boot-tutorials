package zin.rashidi.boot.security.methodauthorization;

import org.springframework.boot.SpringApplication;

public class TestMethodAuthorizationApplication {

    public static void main(String[] args) {
        SpringApplication.from(MethodAuthorizationApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }

}

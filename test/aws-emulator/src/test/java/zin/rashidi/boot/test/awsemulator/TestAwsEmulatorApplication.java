package zin.rashidi.boot.test.awsemulator;

import org.springframework.boot.SpringApplication;

public class TestAwsEmulatorApplication {

    public static void main(String[] args) {
        SpringApplication.from(AwsEmulatorApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }

}

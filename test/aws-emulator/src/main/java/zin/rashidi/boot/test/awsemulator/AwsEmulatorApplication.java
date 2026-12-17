package zin.rashidi.boot.test.awsemulator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AwsEmulatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(AwsEmulatorApplication.class, args);
    }

}

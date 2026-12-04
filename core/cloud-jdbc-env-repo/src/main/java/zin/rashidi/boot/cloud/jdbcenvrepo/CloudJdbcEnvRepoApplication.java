package zin.rashidi.boot.cloud.jdbcenvrepo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cloud.config.server.EnableConfigServer;

@SpringBootConfiguration
@EnableAutoConfiguration
@EnableConfigServer
public class CloudJdbcEnvRepoApplication {

	public static void main(String[] args) {
		SpringApplication.run(CloudJdbcEnvRepoApplication.class, args);
	}

}

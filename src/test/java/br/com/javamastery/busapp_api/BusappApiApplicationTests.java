package br.com.javamastery.busapp_api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(properties = {
		"jwt.secret=chave-de-teste-com-mais-de-32-caracteres-123",
		"jwt.expiration=3600000"
})
@Testcontainers
class BusappApiApplicationTests {

	@Container
	@ServiceConnection
	static PostgreSQLContainer postgres =
			new PostgreSQLContainer(DockerImageName.parse("postgres:18"));

	@Test
	void contextLoads() {
	}

}

package br.com.javamastery.busapp_api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"jwt.secret=chave-de-teste-com-mais-de-32-caracteres-123",
		"jwt.expiration=3600000"
})
class BusappApiApplicationTests {

	@Test
	void contextLoads() {
	}

}

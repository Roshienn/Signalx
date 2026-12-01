package com.signalx.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "signalx.security.jwt.secret=dGVzdC1vbmx5LXNlY3JldC1rZXktZm9yLWp3dC0yNTY=")
class ApiGatewayApplicationTests {

	@Test
	void contextLoads() {
	}

}

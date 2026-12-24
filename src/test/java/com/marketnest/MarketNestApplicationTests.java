package com.marketnest;

import com.marketnest.shared.persistence.PostgresContainerConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(PostgresContainerConfig.class)
class MarketNestApplicationTests {

	@Test
	void contextLoads() {
	}

}

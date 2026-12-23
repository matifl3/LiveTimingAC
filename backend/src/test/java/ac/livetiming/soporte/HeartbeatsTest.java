package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;

/** Con heartbeats, una conexión muerta libera su lugar de espectador (RB-18). */
@SpringBootTest
class HeartbeatsTest {

	@Autowired
	private SimpleBrokerMessageHandler broker;

	@Test
	void mandaHeartbeatsCada10Segundos() {
		// {cada cuánto manda el servidor, cada cuánto espera del cliente}, en ms.
		assertThat(broker.getHeartbeatValue()).containsExactly(10_000, 10_000);
		// Sin scheduler el broker no manda ni controla nada.
		assertThat(broker.getTaskScheduler()).isNotNull();
	}
}

package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;

/** Las fotos llegan en el orden en que se publican (RB-15): {@code finalizada} e {@code inactiva} van una sola vez. */
@SpringBootTest
class OrdenDePublicacionTest {

	@Autowired
	private SimpleBrokerMessageHandler broker;

	@Test
	void publicaPorStompEnOrden() {
		assertThat(broker.isPreservePublishOrder()).isTrue();
	}
}

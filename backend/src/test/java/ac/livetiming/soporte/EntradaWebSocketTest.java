package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * La entrada del WebSocket se procesa en orden de llegada (RB-15): con varios hilos, una desconexión puede
 * adelantarse a su suscripción y dejarla registrada para siempre.
 */
@SpringBootTest
class EntradaWebSocketTest {

	@Autowired
	@Qualifier("clientInboundChannelExecutor")
	private ThreadPoolTaskExecutor entrada;

	@Test
	void procesaLaEntradaDelWebSocketConUnSoloHilo() {
		assertThat(entrada.getCorePoolSize()).isEqualTo(1);
		assertThat(entrada.getMaxPoolSize()).isEqualTo(1);
	}
}

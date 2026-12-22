package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** T-03: el Clock del sistema está disponible como bean. */
@SpringBootTest
class ConfiguracionRelojTest {

	@Autowired
	private Clock reloj;

	@Test
	void inyectaElClock() {
		assertThat(reloj).isNotNull();
	}

	@Test
	void esElRelojDelSistemaEnUtc() {
		assertThat(reloj.getZone()).isEqualTo(ZoneOffset.UTC);
		assertThat(reloj.instant()).isNotNull();
	}
}

package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

/** T-04: el reloj falso se adelanta solo cuando el test lo pide. */
class RelojFalsoTest {

	private static final Instant INICIO = Instant.parse("2026-01-01T00:00:00Z");

	@Test
	void avanzaExactamenteTresSegundos() {
		RelojFalso reloj = new RelojFalso(INICIO);

		reloj.avanzar(Duration.ofSeconds(3));

		assertThat(reloj.instant()).isEqualTo(INICIO.plusSeconds(3));
	}

	@Test
	void noAvanzaSolo() {
		RelojFalso reloj = new RelojFalso(INICIO);

		assertThat(reloj.instant()).isEqualTo(INICIO);
		assertThat(reloj.instant()).isEqualTo(INICIO);
	}

	@Test
	void acumulaVariosAvances() {
		RelojFalso reloj = new RelojFalso(INICIO);

		reloj.avanzar(Duration.ofMillis(250));
		reloj.avanzar(Duration.ofMillis(250));

		assertThat(reloj.instant()).isEqualTo(INICIO.plusMillis(500));
	}

	@Test
	void usaUtc() {
		assertThat(new RelojFalso(INICIO).getZone()).isEqualTo(ZoneOffset.UTC);
	}
}

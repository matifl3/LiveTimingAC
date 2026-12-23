package ac.livetiming.recepcion;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ac.livetiming.soporte.RelojFalso;

/** T-18 y T-19: ventana fija de 1 s por clave y limpieza de claves vencidas (RB-01, RNF-9, C11). */
class LimitadorVentanaTest {

	private static final String IP = "203.0.113.7";

	private RelojFalso reloj;

	@BeforeEach
	void crear() {
		reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	}

	// ---------- T-75 ----------

	@Test
	void limitaConVentanaDeUnMinuto() {
		LimitadorVentana limitador = new LimitadorVentana(reloj, 60, Duration.ofMinutes(1));
		for (int k = 1; k <= 60; k++) {
			assertThat(limitador.permitir(IP)).as("pedido %d", k).isTrue();
			reloj.avanzar(Duration.ofMillis(999));
		}
		assertThat(limitador.permitir(IP)).as("pedido 61, en el mismo minuto").isFalse();

		// La ventana es la del minuto de reloj: en el 00:01:00 empieza otra.
		reloj.avanzar(Duration.ofMinutes(1).minusMillis(60 * 999L));

		assertThat(limitador.permitir(IP)).as("primer pedido del minuto siguiente").isTrue();
	}

	// ---------- T-18 ----------

	@Test
	void limitaADoscientosPaquetesPorSegundoPorIp() {
		LimitadorVentana limitador = new LimitadorVentana(reloj, 200);

		for (int k = 1; k <= 200; k++) {
			assertThat(limitador.permitir(IP)).as("paquete %d", k).isTrue();
		}
		assertThat(limitador.permitir(IP)).as("paquete 201").isFalse();

		reloj.avanzar(Duration.ofSeconds(1));

		assertThat(limitador.permitir(IP)).as("primer paquete del segundo siguiente").isTrue();
	}

	@Test
	void cadaClaveTieneSuPropioTope() {
		LimitadorVentana limitador = new LimitadorVentana(reloj, 2);

		limitador.permitir(IP);
		limitador.permitir(IP);

		assertThat(limitador.permitir(IP)).isFalse();
		assertThat(limitador.permitir("198.51.100.1")).isTrue();
	}

	@Test
	void laVentanaEsFijaYEmpiezaAlPrincipioDeCadaSegundo() {
		LimitadorVentana limitador = new LimitadorVentana(reloj, 1);
		reloj.avanzar(Duration.ofMillis(900));
		limitador.permitir(IP);

		reloj.avanzar(Duration.ofMillis(99));
		assertThat(limitador.permitir(IP)).as("mismo segundo, 999 ms").isFalse();

		reloj.avanzar(Duration.ofMillis(1));
		assertThat(limitador.permitir(IP)).as("segundo siguiente, aunque pasaron solo 100 ms").isTrue();
	}

	@Test
	void unaClaveLimitadaSigueLimitadaAunqueInsista() {
		LimitadorVentana limitador = new LimitadorVentana(reloj, 1);
		limitador.permitir(IP);

		for (int k = 0; k < 1_000; k++) {
			assertThat(limitador.permitir(IP)).isFalse();
		}
	}

	// ---------- T-19 ----------

	@Test
	void limpiaLasClavesVencidas() {
		LimitadorVentana limitador = new LimitadorVentana(reloj, 200);
		limitador.permitir("vieja");

		reloj.avanzar(Duration.ofMinutes(1));
		limitador.permitir("nueva");

		assertThat(limitador.tieneClave("vieja")).isFalse();
		assertThat(limitador.tieneClave("nueva")).isTrue();
	}

	@Test
	void noLimpiaAntesDeUnMinuto() {
		LimitadorVentana limitador = new LimitadorVentana(reloj, 200);
		limitador.permitir("vieja");

		reloj.avanzar(Duration.ofSeconds(59));
		limitador.permitir("nueva");

		assertThat(limitador.tieneClave("vieja")).isTrue();
	}

	@Test
	void noBorraLaClaveDeLaVentanaActual() {
		LimitadorVentana limitador = new LimitadorVentana(reloj, 1);
		reloj.avanzar(Duration.ofMinutes(1));
		limitador.permitir(IP);

		limitador.permitir("otra");

		assertThat(limitador.permitir(IP)).as("sigue limitada dentro del mismo segundo").isFalse();
	}
}

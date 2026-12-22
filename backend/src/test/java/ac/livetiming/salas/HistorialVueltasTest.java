package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;
import ac.livetiming.soporte.RelojFalso;

/** Detección de vueltas (RB-13), a través del auto que recibe cada paquete. */
class HistorialVueltasTest {

	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final Auto auto = new Auto(0);
	private long ts;

	// ---------- T-51 ----------

	@Test
	void primerTimingEsLineaBase() {
		timing(7, 90_000);

		assertThat(auto.vueltas()).isEmpty();
		assertThat(auto.historial().vueltasContadas()).isEqualTo(7);
		assertThat(auto.historial().ultimaContada()).isEqualTo(90_000);
	}

	@Test
	void datoNuloOCeroNoCambiaLaReferencia() {
		timing(null, null);
		assertThat(auto.historial().vueltasContadas()).isNull();

		timing(3, 90_000);
		timing(null, null);
		timing(3, 0);

		assertThat(auto.historial().vueltasContadas()).isEqualTo(3);
		assertThat(auto.historial().ultimaContada()).isEqualTo(90_000);
		assertThat(auto.vueltas()).isEmpty();
	}

	@Test
	void cambioDePilotoReiniciaLaLineaBase() {
		piloto("Ana");
		timing(5, 90_000);
		piloto("Beto");

		assertThat(auto.historial().vueltasContadas()).isNull();
		timing(2, 80_000);
		assertThat(auto.historial().vueltasContadas()).isEqualTo(2);
		assertThat(auto.vueltas()).isEmpty();
	}

	// ---------- ayudas ----------

	private void timing(Integer vueltas, Integer ultima) {
		auto.actualizar(new AutoTiming(0, 1, 1, vueltas, 0.5, 0.0, 0.0, 100.0, 1000, ultima, 0, false, true), ++ts,
				reloj.instant());
	}

	private void piloto(String nombre) {
		auto.actualizar(new AutoSesion(0, nombre, "gt3", "equipo"));
	}
}

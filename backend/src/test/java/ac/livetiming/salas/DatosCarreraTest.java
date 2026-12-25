package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.AutoTiming;

/** Datos de carrera de un auto (rama 14). */
class DatosCarreraTest {

	private final DatosCarrera datos = new DatosCarrera();
	private long ts;

	// ---------- T-141: paradas (RF-4 a RF-8) ----------

	@Test
	void unaPasadaPorBoxesEsUnaParadaConSuTiempoYSusVueltas() {
		pista(3);
		boxes(3);
		boxes(4);
		assertThat(datos.paradas()).isEqualTo(1);
		assertThat(datos.duracionParada()).isEqualTo(500);
		assertThat(datos.vueltasDesdeParada()).isNull();

		pista(4);
		assertThat(datos.duracionParada()).isEqualTo(1000);
		assertThat(datos.vueltasDesdeParada()).isZero();

		pista(6);
		assertThat(datos.paradas()).isEqualTo(1);
		assertThat(datos.duracionParada()).isEqualTo(1000);
		assertThat(datos.vueltasDesdeParada()).isEqualTo(2);
	}

	@Test
	void sinParadasNoHayTiempoNiVueltas() {
		pista(1);
		pista(2);

		assertThat(datos.paradas()).isZero();
		assertThat(datos.duracionParada()).isNull();
		assertThat(datos.vueltasDesdeParada()).isNull();
	}

	@Test
	void antesDeLaLargadaNoCuenta() {
		aplicar(0, false, true, false);
		aplicar(0, true, true, false);

		assertThat(datos.paradas()).isZero();
	}

	@Test
	void salirDeBoxesNoEsUnaParada() {
		boxes(0);
		pista(0);

		assertThat(datos.paradas()).isZero();
	}

	@Test
	void unBoxesSinDatoNoCuentaComoOtraParada() {
		pista(1);
		boxes(1);
		aplicar(1, null, true, true);
		boxes(1);

		assertThat(datos.paradas()).isEqualTo(1);
	}

	@Test
	void desconectarseEnBoxesDejaLaParadaSinTiempo() {
		pista(1);
		boxes(1);
		aplicar(1, true, false, true);
		boxes(1);

		assertThat(datos.paradas()).isEqualTo(1);
		assertThat(datos.duracionParada()).isNull();
		assertThat(datos.vueltasDesdeParada()).isNull();
	}

	@Test
	void unHuecoDeTresSegundosEnBoxesDejaLaParadaSinTiempo() {
		pista(1);
		boxes(1);
		ts += 2500; // con los 500 del siguiente son 3000
		boxes(1);
		assertThat(datos.duracionParada()).isNull();

		pista(1);
		assertThat(datos.duracionParada()).isNull();
		assertThat(datos.vueltasDesdeParada()).isZero();
	}

	@Test
	void unHuecoMenorDeTresSegundosNoLaCorta() {
		pista(1);
		boxes(1);
		ts += 2499;
		boxes(1);

		assertThat(datos.duracionParada()).isEqualTo(2999);
	}

	@Test
	void sinDatoDeVueltasNoSeSabenLasVueltasDesdeLaParada() {
		pista(1);
		boxes(1);
		pista(null);

		assertThat(datos.vueltasDesdeParada()).isNull();
	}

	private void pista(Integer vueltas) {
		aplicar(vueltas, false, true, true);
	}

	private void boxes(Integer vueltas) {
		aplicar(vueltas, true, true, true);
	}

	/** Un timing cada 500 ms, como manda la app. */
	private void aplicar(Integer vueltas, Boolean boxes, boolean conectado, boolean largada) {
		ts += 500;
		datos.aplicar(new AutoTiming(0, 1, 1, vueltas, 0.5, 0.0, 0.0, 100.0, 1000, 0, 0, boxes, conectado), ts,
				largada);
	}
}

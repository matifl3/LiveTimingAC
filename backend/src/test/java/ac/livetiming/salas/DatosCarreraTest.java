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
	void unaBajaDeVueltasSinConfirmarNoDaNegativos() {
		pista(5);
		boxes(5);
		pista(5);
		pista(8);
		pista(0);

		assertThat(datos.vueltasDesdeParada()).isEqualTo(3);
	}

	@Test
	void unDatoSueltoAlSalirDeBoxesNoInflaLasVueltas() {
		pista(5);
		boxes(5);
		pista(0);
		pista(6);

		assertThat(datos.vueltasDesdeParada()).isEqualTo(1);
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

	// ---------- T-142: velocidad máxima e incidente (RF-10 a RF-14) ----------

	@Test
	void guardaLaVelocidadMaximaEnCualquierSesion() {
		assertThat(datos.velocidadMaxima()).isNull();

		correr(212.4, false, false);
		correr(180.0, false, false);
		correr(null, false, false);

		assertThat(datos.velocidadMaxima()).isEqualTo(212.4);
	}

	@Test
	void tresSegundosCasiDetenidoEsUnPosibleIncidente() {
		correr(29.0, false, true);
		ts += 1000;
		correr(29.0, false, true);
		ts += 1000;
		correr(29.0, false, true); // 3000 ms desde el primero, pero con huecos de 1,5 s
		assertThat(datos.incidente()).isTrue();
	}

	@Test
	void noMarcaAntesDeLosTresSegundos() {
		correr(29.0, false, true);
		ts += 999;
		correr(29.0, false, true);
		ts += 999;
		correr(29.0, false, true); // 2998 ms
		assertThat(datos.incidente()).isFalse();
		ts -= 499;
		correr(29.0, false, true); // 2999 ms
		assertThat(datos.incidente()).isFalse();
		ts -= 499;
		correr(29.0, false, true); // 3000 ms
		assertThat(datos.incidente()).isTrue();
	}

	@Test
	void seQuitaAlSuperarLos30KmH() {
		detenido();

		correr(30.0, false, true);

		assertThat(datos.incidente()).isFalse();
	}

	@Test
	void seQuitaAlEntrarABoxesOAlDesconectarse() {
		detenido();
		correr(0.0, true, true);
		assertThat(datos.incidente()).isFalse();

		detenido();
		aplicar(1, false, false, true);
		assertThat(datos.incidente()).isFalse();
	}

	@Test
	void sinLargadaNoHayIncidente() {
		for (int n = 0; n < 10; n++) {
			correr(0.0, false, false);
		}

		assertThat(datos.incidente()).isFalse();
	}

	@Test
	void sinVelocidadOConUnHuecoLaCuentaEmpiezaDeNuevo() {
		for (int n = 0; n < 4; n++) {
			correr(0.0, false, true);
		}
		correr(null, false, true);
		for (int n = 0; n < 4; n++) {
			correr(0.0, false, true);
		}
		assertThat(datos.incidente()).isFalse();

		ts += 1001; // con los 500 del siguiente, 1501
		for (int n = 0; n < 4; n++) {
			correr(0.0, false, true);
		}
		assertThat(datos.incidente()).isFalse();
	}

	/** Siete muestras lentas: 3000 ms. */
	private void detenido() {
		for (int n = 0; n < 7; n++) {
			correr(0.0, false, true);
		}
		assertThat(datos.incidente()).isTrue();
	}

	private void correr(Double vel, boolean boxes, boolean largada) {
		ts += 500;
		datos.aplicar(new AutoTiming(0, 1, 1, 1, 0.5, 0.0, 0.0, vel, 1000, 0, 0, boxes, true), ts, largada);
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

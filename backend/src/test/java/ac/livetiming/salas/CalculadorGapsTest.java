package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.AutoTiming;

/** Cruces y gaps (RB-14), a través del auto que recibe cada paquete. */
class CalculadorGapsTest {

	private final Auto auto = new Auto(0);

	// ---------- T-56 ----------

	@Test
	void interpolaConElTsDeLaApp() {
		timing(auto, 0, 0.0150, 1000);
		assertThat(auto.cruces()).as("la primera muestra no cruza nada").containsOnlyNulls();

		timing(auto, 0, 0.0350, 1200);

		assertThat(auto.cruces()[1]).isNull();
		assertThat(auto.cruces()[2]).isEqualTo(new Cruce(0, 1050));
		assertThat(auto.cruces()[3]).isEqualTo(new Cruce(0, 1150));
		assertThat(auto.cruces()[4]).isNull();
	}

	@Test
	void elBordeCeroLlevaLaVueltaNuevaYSeConservaLaAnterior() {
		timing(auto, 0, 0.9950, 2000);
		timing(auto, 1, 0.0050, 2100);
		assertThat(auto.cruces()[0]).isEqualTo(new Cruce(1, 2050));
		assertThat(auto.crucesAnteriores()[0]).isNull();

		Auto otro = new Auto(1);
		timing(otro, 1, 0.9950, 3000);
		timing(otro, 2, 0.0000, 3100);
		assertThat(otro.cruces()[0]).as("una muestra justo en el borde lo cruza").isEqualTo(new Cruce(2, 3100));
		timing(otro, 2, 0.0100, 3200);
		assertThat(otro.cruces()[0]).as("y no lo cruza otra vez").isEqualTo(new Cruce(2, 3100));
		assertThat(otro.cruces()[1]).isEqualTo(new Cruce(2, 3200));
		assertThat(otro.crucesAnteriores()[0]).isNull();
	}

	@Test
	void guardaElCruceDeLaVueltaAnterior() {
		// Poco más de una vuelta, de a 0,05: dos pasadas por el borde 0.
		for (int paso = 0; paso <= 22; paso++) {
			int diezmilesimas = 9750 + paso * 500;
			timing(auto, diezmilesimas / 10_000, (diezmilesimas % 10_000) / 10_000.0, paso * 100L);
		}

		assertThat(auto.cruces()[0]).isEqualTo(new Cruce(2, 2050));
		assertThat(auto.crucesAnteriores()[0]).isEqualTo(new Cruce(1, 50));
	}

	@Test
	void unaMuestraSinSplineOSinVueltasNoRompeNada() {
		timing(auto, null, 0.0150, 1000);
		timing(auto, 0, null, 1100);

		assertThat(auto.cruces()).containsOnlyNulls();
	}

	// ---------- T-57 ----------

	@Test
	void retrocesoDelSplineNoRegistraCruces() {
		timing(auto, 0, 0.2000, 1000);
		timing(auto, 0, 0.2500, 1500);
		timing(auto, 0, 0.2200, 2000);
		assertThat(auto.cruces()[23]).as("marcha atrás").isEqualTo(new Cruce(0, 1300));

		timing(auto, 0, 0.2700, 2500);

		assertThat(auto.cruces()[23]).as("repasar no registra").isEqualTo(new Cruce(0, 1300));
		assertThat(auto.cruces()[25]).isEqualTo(new Cruce(0, 1500));
		assertThat(auto.cruces()[26]).isEqualTo(new Cruce(0, 2400));
		assertThat(auto.crucesAnteriores()).containsOnlyNulls();
	}

	@Test
	void saltoDeMasDeUnDecimoNoRegistraCruces() {
		timing(auto, 0, 0.1000, 1000);
		timing(auto, 0, 0.2000, 1500);
		assertThat(auto.cruces()[20]).as("un décimo justo sí registra").isEqualTo(new Cruce(0, 1500));

		timing(auto, 0, 0.3001, 2000);
		assertThat(auto.cruces()[30]).isNull();
		timing(auto, 0, 0.3200, 2500);
		assertThat(auto.cruces()[31]).as("se sigue desde la muestra nueva").isNotNull();

		// Un valor absurdo no puede recorrer millones de bordes.
		timing(auto, Integer.MAX_VALUE, 0.5000, 3000);
		assertThat(auto.cruces()[50]).isNull();
	}

	@Test
	void muestraSinDatoOBajaAisladaNoRegistraCruces() {
		timing(auto, 3, 0.1000, 1000);
		timing(auto, 3, null, 1100);
		timing(auto, null, 0.9000, 1200);
		timing(auto, 0, 0.5000, 1300);
		assertThat(auto.cruces()).containsOnlyNulls();

		timing(auto, 3, 0.1500, 1500);

		assertThat(auto.cruces()[15]).as("interpola desde la última muestra buena").isEqualTo(new Cruce(3, 1500));
		assertThat(auto.cruces()[11]).isEqualTo(new Cruce(3, 1100));
	}

	@Test
	void trasUnaBajaConfirmadaSeVuelveARegistrar() {
		timing(auto, 3, 0.1000, 1000);
		timing(auto, 3, 0.1500, 1500);
		timing(auto, 0, 0.0000, 2000);
		timing(auto, 0, 0.0100, 2100);
		assertThat(auto.cruces()).containsOnlyNulls();

		timing(auto, 0, 0.0200, 2200);

		assertThat(auto.cruces()[2]).isEqualTo(new Cruce(0, 2200));
	}

	// ---------- ayudas ----------

	private static void timing(Auto auto, Integer vueltas, Double spline, long ts) {
		auto.actualizar(new AutoTiming(auto.i(), 1, 1, vueltas, spline, 0.0, 0.0, 100.0, 1000, 0, 0, false, true), ts,
				Instant.EPOCH);
	}
}

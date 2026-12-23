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

	// ---------- ayudas ----------

	private static void timing(Auto auto, Integer vueltas, Double spline, long ts) {
		auto.actualizar(new AutoTiming(auto.i(), 1, 1, vueltas, spline, 0.0, 0.0, 100.0, 1000, 0, 0, false, true), ts,
				Instant.EPOCH);
	}
}

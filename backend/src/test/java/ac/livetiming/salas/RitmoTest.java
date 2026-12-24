package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** El ritmo: mediana de referencia, qué vueltas cuentan y promedio. */
class RitmoTest {

	private final List<Vuelta> vueltas = new ArrayList<>();

	@Test
	void medianaConCantidadImpar() {
		vueltas(92_000, 90_000, 91_000);

		assertThat(ritmo().mediana()).isEqualTo(91_000);
	}

	@Test
	void medianaConCantidadPar() {
		vueltas(90_000, 93_000, 91_000, 92_001);

		// (91 000 + 92 001) / 2 = 91 500,5
		assertThat(ritmo().mediana()).isEqualTo(91_501);
	}

	@Test
	void el107ExactoCuenta() {
		vueltas(100_000, 100_000, 100_000, 107_000, 107_001);

		assertThat(ritmo().cuenta()).containsExactly(true, true, true, true, false);
	}

	@Test
	void el107SeMideContraLaMedianaSinRedondear() {
		// Mediana 100 000,5: el 107 % es 107 000,535. Redondeada a 100 001 dejaría pasar los 107 001.
		vueltas(1, 100_000, 100_001, 107_000);
		assertThat(ritmo().cuenta()).containsExactly(true, true, true, true);

		vueltas.remove(3);
		vuelta(107_001, false);
		assertThat(ritmo().cuenta()).containsExactly(true, true, true, false);
	}

	@Test
	void unaVueltaRecortadaNoDejaLentasALasNormales() {
		vueltas(90_000, 90_200, 60_000, 90_100);

		assertThat(ritmo().cuenta()).containsExactly(true, true, true, true);
	}

	@Test
	void excluyeBoxesYSinTiempo() {
		vuelta(90_000, false);
		vuelta(95_000, true);
		vuelta(null, false);
		vuelta(92_000, false);

		Ritmo ritmo = ritmo();

		assertThat(ritmo.cuenta()).containsExactly(true, false, false, true);
		assertThat(ritmo.mediana()).as("la de boxes no entra en la referencia").isEqualTo(91_000);
		assertThat(ritmo.promedio()).isEqualTo(91_000);
	}

	@Test
	void promediaLasUltimasCincoQueCuentan() {
		vueltas(96_000, 90_000, 91_000, 92_000, 93_000, 94_000);
		vuelta(200_000, false);
		vuelta(91_000, true);

		assertThat(ritmo().promedio()).isEqualTo(92_000);
	}

	@Test
	void conMenosDeCincoPromediaLasQueHayYRedondea() {
		vueltas(90_000);
		assertThat(ritmo().promedio()).isEqualTo(90_000);

		vueltas(90_001);
		assertThat(ritmo().promedio()).isEqualTo(90_001);
	}

	@Test
	void sinVueltasQueCuentenNoHayRitmo() {
		assertThat(ritmo()).isEqualTo(new Ritmo(null, List.of(), null));

		vuelta(90_000, true);
		vuelta(null, false);

		assertThat(ritmo()).isEqualTo(new Ritmo(null, List.of(false, false), null));
	}

	@Test
	void recalculaAlBorrarLaMasVieja() {
		vueltas(80_000, 80_000, 90_000);
		assertThat(ritmo().cuenta()).containsExactly(true, true, false);

		vueltas.remove(0);

		assertThat(ritmo().cuenta()).containsExactly(true, true);
		assertThat(ritmo().promedio()).isEqualTo(85_000);
	}

	@Test
	void noDesbordaConTiemposAbsurdos() {
		vueltas(Integer.MAX_VALUE, Integer.MAX_VALUE);

		assertThat(ritmo().mediana()).isEqualTo(Integer.MAX_VALUE);
		assertThat(ritmo().promedio()).isEqualTo(Integer.MAX_VALUE);
		assertThat(ritmo().cuenta()).containsExactly(true, true);
	}

	// ---------- ayudas ----------

	private Ritmo ritmo() {
		return Ritmo.calcular(vueltas);
	}

	private void vueltas(int... tiempos) {
		for (int tiempo : tiempos) {
			vuelta(tiempo, false);
		}
	}

	private void vuelta(Integer tiempo, boolean boxes) {
		vueltas.add(new Vuelta(vueltas.size() + 1, tiempo, 1000, boxes));
	}
}

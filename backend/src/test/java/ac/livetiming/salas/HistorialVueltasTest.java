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

	@Test
	void cambioDePilotoBorraLoPendiente() {
		piloto("Ana");
		timing(1, 95_000);
		timing(2, 95_000);
		piloto("Beto");
		timing(3, 0);
		avanzar(3000);
		timing(3, 0);
		assertThat(auto.vueltas()).as("la pendiente de Ana no reaparece").isEmpty();

		timing(3, 90_000);
		piloto("Ana");
		timing(1, 0);
		timing(2, 0);
		assertThat(auto.vueltas()).as("el cambio de ultima de Beto no se usa").isEmpty();
		assertThat(auto.historial().ultimaContada()).isNull();
	}

	// ---------- T-52 ----------

	@Test
	void registraVueltaCuandoSubeVueltasYCambiaUltima() {
		timing(0, 0);
		timing(1, 95_000);
		long tsSegunda = timing(2, 95_000);
		avanzar(1500);
		timing(2, 94_000);

		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::tiempo)
				.containsExactly(tuple(1, 95_000), tuple(2, 94_000));
		assertThat(auto.vueltas().get(1).ts()).as("el ts es el de la subida").isEqualTo(tsSegunda);
	}

	@Test
	void aceptaElOrdenInversoDeLasDosSenales() {
		timing(1, 95_000);
		timing(1, 93_000);
		avanzar(500);
		timing(1, 94_000);
		avanzar(2000);
		timing(2, 94_000);

		assertThat(auto.vueltas()).as("vale el último cambio, hasta 2 s exactos")
				.extracting(Vuelta::numero, Vuelta::tiempo).containsExactly(tuple(2, 94_000));
	}

	@Test
	void descartaUltimaSinSubidaPasados2Segundos() {
		timing(1, 95_000);
		timing(1, 94_000);
		avanzar(2001);
		timing(2, 94_000);
		assertThat(auto.vueltas()).isEmpty();

		avanzar(2000);
		timing(2, 94_000);
		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::tiempo).containsExactly(tuple(2, null));
	}

	// ---------- T-53 ----------

	@Test
	void registraSinTiempoTrasDosSegundos() {
		timing(1, 95_000);
		timing(2, 95_000);
		avanzar(1999);
		timing(2, 95_000);
		assertThat(auto.vueltas()).isEmpty();

		avanzar(1);
		timing(2, 0);
		timing(2, 96_000);

		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::tiempo).containsExactly(tuple(2, null));
	}

	@Test
	void unCambioTardioSeAsignaALaPendiente() {
		timing(1, 95_000);
		timing(2, 95_000);
		avanzar(5000);
		timing(2, 94_000);

		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::tiempo).containsExactly(tuple(2, 94_000));
	}

	@Test
	void subidaConUnaPendienteLaCierraSinTiempo() {
		timing(1, 95_000);
		timing(2, 95_000);
		timing(3, 94_000);

		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::tiempo)
				.containsExactly(tuple(2, null), tuple(3, 94_000));
	}

	// ---------- T-54 ----------

	@Test
	void noDuplicaPorAutoYNumero() {
		timing(1, 95_000);
		timing(2, 94_000);
		timing(2, 94_000);
		avanzar(3000);
		timing(2, 93_000);

		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::tiempo).containsExactly(tuple(2, 94_000));
	}

	@Test
	void saltoDejaLasIntermediasSinTiempo() {
		timing(1, 95_000);
		long tsSalto = timing(4, 94_000);

		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::tiempo, Vuelta::ts)
				.containsExactly(tuple(2, null, tsSalto), tuple(3, null, tsSalto), tuple(4, 94_000, tsSalto));
	}

	// ---------- T-55 ----------

	@Test
	void bajaAisladaSeIgnora() {
		timing(4, 95_000);
		timing(5, 94_000);
		auto.cruces()[0] = new Cruce(0, 500);
		timing(6, 94_000);
		timing(0, 80_000);
		timing(null, null);
		timing(6, 93_000);

		assertThat(auto.vueltas()).as("la pendiente sigue en pie").extracting(Vuelta::numero, Vuelta::tiempo)
				.containsExactly(tuple(5, 94_000), tuple(6, 93_000));
		// Ya recuperado, otra baja suelta tampoco confirma a la anterior.
		timing(0, 80_000);

		assertThat(auto.historial().vueltasContadas()).isEqualTo(6);
		assertThat(auto.historial().ultimaContada()).as("la ultima del dato suelto no cuenta").isEqualTo(93_000);
		assertThat(auto.vueltas()).hasSize(2);
		assertThat(auto.cruces()[0]).isEqualTo(new Cruce(0, 500));
	}

	@Test
	void bajaRepetidaNoConfirma() {
		timing(4, 95_000);
		timing(5, 94_000);
		auto.cruces()[0] = new Cruce(0, 500);
		long tsBaja = timing(0, 0);
		// El mismo datagrama otra vez, con el mismo ts.
		timingConTs(tsBaja, 0, 0);

		assertThat(auto.vueltas()).extracting(Vuelta::numero).containsExactly(5);
		assertThat(auto.cruces()[0]).isEqualTo(new Cruce(0, 500));

		timing(0, 0);
		assertThat(auto.vueltas()).as("un segundo dato distinto sí confirma").isEmpty();
	}

	@Test
	void bajaConfirmadaBorraLoPendiente() {
		timing(5, 95_000);
		timing(5, 94_000);
		avanzar(3000);
		timing(6, 94_000);
		timing(1, 0);
		timing(1, 0);
		avanzar(3000);
		timing(1, 0);
		assertThat(auto.vueltas()).as("la pendiente no reaparece").isEmpty();
		assertThat(auto.historial().ultimaContada()).isNull();

		timing(1, 90_000);
		timing(0, 0);
		timing(0, 0);
		timing(1, 0);
		assertThat(auto.vueltas()).as("el cambio de ultima guardado no se usa").isEmpty();
	}

	@Test
	void bajaConfirmadaReiniciaHistorialYCruces() {
		timing(4, 95_000);
		timing(5, 94_000);
		auto.cruces()[0] = new Cruce(0, 500);
		timing(0, 0);
		timing(null, null);
		assertThat(auto.vueltas()).hasSize(1);
		timing(1, 0);

		assertThat(auto.vueltas()).isEmpty();
		assertThat(auto.cruces()).containsOnlyNulls();
		assertThat(auto.historial().vueltasContadas()).as("el segundo timing es la línea base").isEqualTo(1);
		timing(2, 90_000);
		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::tiempo).containsExactly(tuple(2, 90_000));
	}

	@Test
	void guardaComoMaximo200Vueltas() {
		timing(0, 0);
		for (int vuelta = 1; vuelta <= 201; vuelta++) {
			timing(vuelta, 90_000 + vuelta);
		}
		assertThat(auto.vueltas()).hasSize(200);
		assertThat(auto.vueltas().get(0).numero()).as("se borra la más vieja").isEqualTo(2);

		// Un salto enorme no puede trabar al hilo escritor.
		timing(Integer.MAX_VALUE, 80_000);

		assertThat(auto.vueltas()).hasSize(200);
		assertThat(auto.vueltas().get(199).numero()).isEqualTo(Integer.MAX_VALUE);
		assertThat(auto.vueltas().get(0).numero()).isEqualTo(Integer.MAX_VALUE - 199);
	}

	// ---------- T-114 ----------

	@Test
	void marcaBoxesEnLaVueltaQueSeRecorre() {
		timing(1, 95_000);
		timing(2, 95_000);
		timingEnBoxes(2, 95_000);
		timing(2, 94_000);
		timing(3, 94_000);
		// El tiempo llega después de la subida: la marca es de la vuelta que se recorrió.
		timing(3, 130_000);
		timing(4, 93_000);

		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::boxes)
				.containsExactly(tuple(2, false), tuple(3, true), tuple(4, false));
	}

	@Test
	void marcaEntradaYSalidaSiElPitCruzaLaLinea() {
		timing(1, 95_000);
		timing(2, 95_000);
		timingEnBoxes(2, 95_000);
		timingEnBoxes(3, 120_000);
		timing(3, 120_000);
		timing(4, 130_000);
		timing(5, 94_000);

		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::boxes)
				.containsExactly(tuple(2, false), tuple(3, true), tuple(4, true), tuple(5, false));
	}

	@Test
	void marcaLosBoxesDeLaLineaBaseYNoLosDeUnaBajaIgnorada() {
		timingEnBoxes(1, 95_000);
		timing(2, 94_000);
		timingEnBoxes(0, 0);
		timing(2, 94_000);
		timing(3, 93_000);

		assertThat(auto.vueltas()).extracting(Vuelta::numero, Vuelta::boxes)
				.containsExactly(tuple(2, true), tuple(3, false));
	}

	@Test
	void boxesSinDatoNoMarca() {
		timing(1, 95_000);
		aplicar(++ts, 1, 95_000, null);
		timing(2, 94_000);

		assertThat(auto.vueltas()).extracting(Vuelta::boxes).containsExactly(false);
	}

	@Test
	void laVersionSubeConCadaCambio() {
		timing(1, 95_000);
		int inicial = auto.historial().version();
		timing(1, 95_000);
		assertThat(auto.historial().version()).as("sin vueltas nuevas no cambia").isEqualTo(inicial);

		timing(2, 94_000);
		int conUna = auto.historial().version();
		assertThat(conUna).isGreaterThan(inicial);

		timing(0, 0);
		timing(0, 0);
		assertThat(auto.historial().version()).as("borrar también es un cambio").isGreaterThan(conUna);
	}

	@Test
	void elRitmoSeRecalculaSoloSiCambiaElHistorial() {
		timing(1, 95_000);
		timing(2, 94_000);
		Ritmo ritmo = auto.historial().ritmo();
		timing(2, 94_000);
		assertThat(auto.historial().ritmo()).isSameAs(ritmo);

		timing(3, 90_000);
		assertThat(auto.historial().ritmo().promedio()).isEqualTo(92_000);
	}

	// ---------- ayudas ----------

	private long timing(Integer vueltas, Integer ultima) {
		aplicar(++ts, vueltas, ultima, false);
		return ts;
	}

	private void timingEnBoxes(Integer vueltas, Integer ultima) {
		aplicar(++ts, vueltas, ultima, true);
	}

	private void timingConTs(long tsRepetido, Integer vueltas, Integer ultima) {
		aplicar(tsRepetido, vueltas, ultima, false);
	}

	private void aplicar(long tsDelTiming, Integer vueltas, Integer ultima, Boolean boxes) {
		auto.actualizar(new AutoTiming(0, 1, 1, vueltas, null, 0.0, 0.0, 100.0, 1000, ultima, 0, boxes, true),
				tsDelTiming, reloj.instant());
	}

	private void avanzar(long ms) {
		reloj.avanzar(Duration.ofMillis(ms));
	}

	private void piloto(String nombre) {
		auto.actualizar(new AutoSesion(0, nombre, "gt3", "equipo"));
	}
}

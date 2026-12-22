package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;
import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;

/** Orden, visibilidad, número, nombre y estado de cada fila (RB-12). */
class ClasificadorTest {

	private static final String CLAVE = "0123456789abcdeffedcba9876543210";
	private static final String A = "aaaaaaaa";
	private static final int PRACTICA = 0;
	private static final int QUALY = 1;
	private static final int CARRERA = 2;

	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final RegistroSalas registro = new RegistroSalas(new ContadoresDiagnostico(), reloj);
	private long seq;
	private long ts;

	// ---------- T-47 ----------

	@Test
	void carreraOrdenaPorPosVivo() {
		sesion(CARRERA, piloto(0, "Ana"), piloto(1, "Beto"), piloto(2, "Ciro"));
		timing(enCarrera(0, 3), enCarrera(1, 1), enCarrera(2, 2));

		assertThat(nombres()).containsExactly("Beto", "Ciro", "Ana");
	}

	@Test
	void sinPosVivoVaAlFinalPorIndice() {
		sesion(CARRERA, piloto(0, "Ana"), piloto(1, "Beto"), piloto(2, "Ciro"), piloto(3, "Dani"));
		timing(enCarrera(0, 0), enCarrera(2, 1), enCarrera(3, null));

		assertThat(nombres()).as("0, null y sin ningún timing van después, por i")
				.containsExactly("Ciro", "Ana", "Beto", "Dani");
	}

	@Test
	void numeraSinHuecos() {
		sesion(CARRERA, piloto(0, "Ana"), piloto(3, "Beto"), piloto(7, "Ciro"));
		timing(enCarrera(0, 9), enCarrera(3, 4), enCarrera(7, 20));

		assertThat(filas()).extracting(Fila::posicion).containsExactly(1, 2, 3);
		assertThat(filas()).extracting(f -> f.auto().i()).containsExactly(3, 0, 7);
	}

	// ---------- T-48 ----------

	@Test
	void practicaOrdenaPorMejorMayorACero() {
		for (int tipo : new int[] { PRACTICA, QUALY }) {
			sesion(tipo, piloto(0, "Ana"), piloto(1, "Beto"), piloto(2, "Ciro"));
			timing(auto(0, 1, 92_000, false, true), auto(1, 2, 90_000, false, true), auto(2, 3, 91_000, false, true));

			assertThat(nombres()).as("tipo %d", tipo).containsExactly("Beto", "Ciro", "Ana");
		}
	}

	@Test
	void sinVueltaVaAlFinalPorIndice() {
		sesion(PRACTICA, piloto(0, "Ana"), piloto(1, "Beto"), piloto(2, "Ciro"), piloto(3, "Dani"));
		timing(auto(0, 1, 0, false, true), auto(1, 2, null, false, true), auto(2, 3, 90_000, false, true));

		assertThat(nombres()).containsExactly("Ciro", "Ana", "Beto", "Dani");
	}

	// ---------- T-49 ----------

	@Test
	void empateLoGanaQuienMarcoPrimero() {
		sesion(QUALY, piloto(0, "Ana"), piloto(1, "Beto"));
		timing(conMejor(0, 95_000), conMejor(1, 90_000));
		reloj.avanzar(Duration.ofSeconds(1));
		timing(conMejor(0, 90_000), conMejor(1, 90_000));

		assertThat(nombres()).containsExactly("Beto", "Ana");

		reloj.avanzar(Duration.ofSeconds(1));
		timing(conMejor(0, 90_000), conMejor(1, 0));
		timing(conMejor(0, 90_000), conMejor(1, 90_000));
		assertThat(nombres()).as("un 0 no borra la hora").containsExactly("Beto", "Ana");
	}

	@Test
	void laHoraDelMejorSobreviveAlReemplazoDelEmisor() {
		sesion(QUALY, piloto(0, "Ana"), piloto(1, "Beto"));
		timing(conMejor(1, 90_000));
		reloj.avanzar(Duration.ofSeconds(6));

		// La app se reinicia: emisor nuevo y ts desde cero.
		aplicar(new PaqueteTiming(CLAVE, "bbbbbbbb", 1, null, null, 100,
				List.of(conMejor(0, 90_000), conMejor(1, 90_000))));

		assertThat(nombres()).containsExactly("Beto", "Ana");
	}

	@Test
	void cambioDePilotoBorraLaHoraDelMejor() {
		sesion(QUALY, piloto(0, "Ana"), piloto(1, "Beto"));
		timing(conMejor(0, 90_000));
		reloj.avanzar(Duration.ofSeconds(1));
		timing(conMejor(1, 90_000));
		assertThat(nombres()).containsExactly("Ana", "Beto");

		sesion(QUALY, piloto(0, "Otro"), piloto(1, "Beto"));
		reloj.avanzar(Duration.ofSeconds(1));
		timing(conMejor(0, 90_000), conMejor(1, 90_000));

		assertThat(nombres()).containsExactly("Beto", "Otro");
	}

	// ---------- T-50 ----------

	@Test
	void sinTipoConfirmadoOrdenaPorPosVivo() {
		sesion(-1, piloto(0, "Ana"), piloto(1, "Beto"));
		timing(auto(0, 2, 90_000, false, true), auto(1, 1, 95_000, false, true));

		assertThat(nombres()).containsExactly("Beto", "Ana");
	}

	@Test
	void tipoMenosUnoMantieneElUltimoTipoConfirmado() {
		sesion(QUALY, piloto(0, "Ana"), piloto(1, "Beto"));
		timing(auto(0, 2, 90_000, false, true), auto(1, 1, 95_000, false, true));
		sesion(-1, piloto(0, "Ana"), piloto(1, "Beto"));

		assertThat(nombres()).containsExactly("Ana", "Beto");
	}

	@Test
	void desconectadoVaAlFinalConEstado() {
		sesion(QUALY, piloto(0, "Ana"), piloto(1, "Beto"), piloto(2, "Ciro"), piloto(3, "Dani"));
		timing(auto(0, 1, 90_000, false, false), auto(1, 2, 95_000, false, true), auto(2, 3, 91_000, true, false),
				auto(3, 4, 0, false, null));

		assertThat(nombres()).as("cada grupo con el mismo criterio; null cuenta como conectado")
				.containsExactly("Beto", "Dani", "Ana", "Ciro");
		assertThat(filas()).extracting(Fila::posicion).containsExactly(1, 2, 3, 4);
		assertThat(filas()).extracting(Fila::estado).containsExactly(EstadoAuto.EN_PISTA, EstadoAuto.EN_PISTA,
				EstadoAuto.DESCONECTADO, EstadoAuto.DESCONECTADO);
	}

	@Test
	void desconectadoSinNombreSeMuestraConElUltimo() {
		sesion(CARRERA, piloto(0, "Ana"), piloto(1, "Beto"));
		timing(enCarrera(0, 1), auto(1, 2, 0, false, false));
		sesion(CARRERA, piloto(0, "Ana"), piloto(1, ""));

		assertThat(nombres()).containsExactly("Ana", "Beto");
		assertThat(filas().getLast().estado()).isEqualTo(EstadoAuto.DESCONECTADO);
	}

	@Test
	void ocultaSlotsSinPiloto() {
		sesion(CARRERA, piloto(0, ""), piloto(1, "Beto"), piloto(2, null), piloto(3, ""), piloto(4, "Eli"));
		timing(enCarrera(0, 1), enCarrera(1, 2), auto(3, 3, 0, false, false), enCarrera(4, 4));

		assertThat(nombres()).as("sin nombre y sin haberlo tenido no se muestra, ni desconectado")
				.containsExactly("Beto", "Eli");
		assertThat(filas()).extracting(Fila::posicion).containsExactly(1, 2);

		sesion(CARRERA, piloto(1, ""), piloto(4, "Eli"));
		assertThat(nombres()).as("conectado y sin nombre: oculto").containsExactly("Eli");
	}

	@Test
	void estadoBoxesOEnPista() {
		sesion(CARRERA, piloto(0, "Ana"), piloto(1, "Beto"), piloto(2, "Ciro"), piloto(3, "Dani"));
		timing(auto(0, 1, 0, true, true), auto(1, 2, 0, false, true), auto(2, 3, 0, null, true));

		assertThat(filas()).extracting(Fila::estado).containsExactly(EstadoAuto.BOXES, EstadoAuto.EN_PISTA,
				EstadoAuto.EN_PISTA, EstadoAuto.EN_PISTA);
	}

	// -- fin de los tests --

	private List<Fila> filas() {
		return Clasificador.clasificar(registro.porClave(CLAVE).orElseThrow());
	}

	private List<String> nombres() {
		return filas().stream().map(Fila::piloto).toList();
	}

	private static AutoSesion piloto(int i, String nombre) {
		return new AutoSesion(i, nombre, "tcr", "");
	}

	private static AutoTiming auto(int i, Integer posVivo, Integer mejor, Boolean boxes, Boolean conectado) {
		return new AutoTiming(i, posVivo, posVivo, 0, 0.5, 0.0, 0.0, 100.0, 1000, 0, mejor, boxes, conectado);
	}

	private static AutoTiming conMejor(int i, Integer mejor) {
		return auto(i, i + 1, mejor, false, true);
	}

	private static AutoTiming enCarrera(int i, Integer posVivo) {
		return auto(i, posVivo, 0, false, true);
	}

	private void sesion(int tipo, AutoSesion... autos) {
		aplicar(new PaqueteSesion(CLAVE, A, ++seq, null, null, "monza", "", tipo, "", Arrays.asList(autos)));
	}

	private void timing(AutoTiming... autos) {
		ts += 500;
		aplicar(new PaqueteTiming(CLAVE, A, ++seq, null, null, ts, List.of(autos)));
	}

	private void aplicar(Paquete paquete) {
		assertThat(registro.aplicar(new PaqueteRecibido(paquete, new InetSocketAddress("203.0.113.7", 50000))))
				.isTrue();
	}
}

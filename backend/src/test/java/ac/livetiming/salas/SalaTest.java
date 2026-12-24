package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;
import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;

/** Estado de una sala: plantel, orden, partes, emisor, reinicio y tipos (RB-06 a RB-11, RB-19). */
class SalaTest {

	private static final String CLAVE = "0123456789abcdeffedcba9876543210";
	private static final String A = "aaaaaaaa";
	private static final String B = "bbbbbbbb";
	private static final InetSocketAddress ORIGEN = new InetSocketAddress("203.0.113.7", 50000);

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final RegistroSalas registro = new RegistroSalas(contadores, reloj);

	// ---------- T-31 ----------

	@Test
	void upsertPorIndice() {
		assertThat(aplicar(sesion(A, 1, piloto(0, "Ana"), piloto(1, "Beto")))).isTrue();
		assertThat(sala().indices()).containsExactly(0, 1);

		aplicar(sesion(A, 2, piloto(0, "Ana"), piloto(1, "Beto"), piloto(2, "Ciro")));

		assertThat(sala().indices()).containsExactly(0, 1, 2);
		assertThat(sala().auto(2).piloto()).isEqualTo("Ciro");
		assertThat(sala().pista()).isEqualTo("monza");
		assertThat(sala().tipo()).isEqualTo(2);
	}

	// ---------- T-32 ----------

	@Test
	void descartaSesionConSeqMenorOIgual() {
		aplicar(sesion(A, 5, piloto(0, "Ana")));

		assertThat(aplicar(sesion(A, 5, piloto(0, "Repetido")))).isFalse();
		assertThat(aplicar(sesion(A, 4, piloto(0, "Viejo")))).isFalse();

		assertThat(sala().auto(0).piloto()).isEqualTo("Ana");
		assertThat(contadores.valor(ContadoresDiagnostico.SESION_OBSOLETOS)).isEqualTo(2);
		assertThat(aplicar(sesion(A, 6, piloto(0, "Beto")))).isTrue();
	}

	@Test
	void aceptaLaParteCeroDespuesDeLaUno() {
		assertThat(aplicar(parte(A, 11, 1, 2, piloto(1, "Beto")))).isTrue();
		assertThat(aplicar(parte(A, 10, 0, 2, piloto(0, "Ana")))).isTrue();

		assertThat(sala().indices()).containsExactly(0, 1);
		assertThat(aplicar(parte(A, 10, 0, 2, piloto(0, "Ana")))).as("parte ya aplicada").isFalse();
		assertThat(contadores.valor(ContadoresDiagnostico.SESION_OBSOLETOS)).isEqualTo(1);
	}

	// ---------- T-33 ----------

	@Test
	void descartaTimingMasViejoPorAuto() {
		aplicar(sesion(A, 1, piloto(0, "Ana"), piloto(1, "Beto")));
		aplicar(timing(A, 2000, en(0, 0.5)));

		assertThat(aplicar(timing(A, 1500, en(0, 0.1), en(1, 0.2)))).as("el auto 1 sí se actualiza").isTrue();

		assertThat(sala().auto(0).ultimoTiming().spline()).isEqualTo(0.5);
		assertThat(sala().auto(1).ultimoTiming().spline()).isEqualTo(0.2);
		assertThat(contadores.valor(ContadoresDiagnostico.TIMING_VIEJO)).isEqualTo(1);
		assertThat(aplicar(timing(A, 1000, en(0, 0.1)))).as("ningún auto aplicado").isFalse();
	}

	@Test
	void toleraDesordenChicoConMismoTs() {
		aplicar(sesion(A, 1, piloto(0, "Ana")));
		aplicar(timing(A, 2000, en(0, 0.5)));

		assertThat(aplicar(timing(A, 2000, en(0, 0.6)))).isTrue();

		assertThat(sala().auto(0).ultimoTiming().spline()).isEqualTo(0.6);
		assertThat(contadores.valor(ContadoresDiagnostico.TIMING_VIEJO)).isZero();
	}

	// ---------- T-34 ----------

	@Test
	void aplicaCadaParteAlLlegar() {
		aplicar(parte(A, 11, 1, 2, piloto(1, "Beto")));

		assertThat(sala().indices()).as("sin esperar a la parte 0").containsExactly(1);
		assertThat(aplicar(timing(A, 1000, en(1, 0.3)))).isTrue();

		aplicar(parte(A, 10, 0, 2, piloto(0, "Ana")));
		assertThat(sala().indices()).containsExactly(0, 1);
	}

	// ---------- T-35 ----------

	@Test
	void borraPilotoSoloTrasRondaCompleta() {
		aplicar(sesion(A, 1, piloto(0, "Ana"), piloto(1, "Beto"), piloto(2, "Ciro")));

		aplicar(parte(A, 2, 0, 2, piloto(0, "Ana")));
		assertThat(sala().indices()).as("falta una parte").containsExactly(0, 1, 2);

		aplicar(parte(A, 3, 1, 2, piloto(2, "Ciro")));
		assertThat(sala().indices()).containsExactly(0, 2);

		aplicar(sesion(A, 4, piloto(2, "Ciro")));
		assertThat(sala().indices()).as("un sesion sin partes es una ronda completa").containsExactly(2);
		assertThat(contadores.valor(ContadoresDiagnostico.RONDAS_INCOMPLETAS)).isZero();
	}

	@Test
	void rondaIncompletaNoBorra() {
		aplicar(sesion(A, 1, piloto(0, "Ana"), piloto(1, "Beto")));
		aplicar(parte(A, 2, 0, 2, piloto(0, "Ana")));

		aplicar(parte(A, 4, 0, 2, piloto(0, "Ana")));

		assertThat(sala().indices()).containsExactly(0, 1);
		assertThat(contadores.valor(ContadoresDiagnostico.RONDAS_INCOMPLETAS)).isEqualTo(1);
	}

	// ---------- T-36 ----------

	@Test
	void ignoraTimingDeAutoFueraDelPlantel() {
		aplicar(sesion(A, 1, piloto(0, "Ana")));

		assertThat(aplicar(timing(A, 1000, en(0, 0.1), en(7, 0.2)))).isTrue();
		assertThat(aplicar(timing(A, 1500, en(7, 0.2)))).isFalse();

		assertThat(sala().indices()).containsExactly(0);
		assertThat(contadores.valor(ContadoresDiagnostico.AUTO_SIN_PLANTEL)).isEqualTo(2);
	}

	// ---------- T-37 ----------

	@Test
	void cambioDePilotoReiniciaHistorialDelAuto() {
		aplicar(sesion(A, 1, piloto(0, "Ana"), piloto(1, "Beto")));
		cargarHistorial(0);
		cargarHistorial(1);

		aplicar(sesion(A, 2, piloto(0, "Otro"), piloto(1, "Beto")));

		assertThat(sala().auto(0).vueltas()).isEmpty();
		assertThat(sala().auto(0).cruces()).containsOnlyNulls();
		assertThat(sala().auto(1).vueltas()).hasSize(1);
	}

	@Test
	void nombreVacioConservaElHistorial() {
		aplicar(sesion(A, 1, piloto(0, "Ana")));
		cargarHistorial(0);

		aplicar(sesion(A, 2, piloto(0, "")));
		aplicar(sesion(A, 3, piloto(0, null)));
		aplicar(sesion(A, 4, piloto(0, "Ana")));
		assertThat(sala().auto(0).vueltas()).hasSize(1);

		aplicar(sesion(A, 5, piloto(0, "")));
		aplicar(sesion(A, 6, piloto(0, "Otro")));
		assertThat(sala().auto(0).vueltas()).as("se compara con el último nombre que tuvo").isEmpty();
	}

	@Test
	void unNullPisaElDatoAnterior() {
		aplicar(sesion(A, 1, piloto(0, "Ana")));
		aplicar(timing(A, 1000, en(0, 0.5)));

		aplicar(cabecera(A, 2, null, "", 2, "", new AutoSesion(0, null, null, null)));
		aplicar(timing(A, 1500, new AutoTiming(0, null, null, null, null, null, null, null, null, null, null, null,
				null)));

		assertThat(sala().pista()).isNull();
		assertThat(sala().auto(0).piloto()).isNull();
		assertThat(sala().auto(0).ultimoTiming().spline()).isNull();
	}

	// ---------- T-38 ----------

	@Test
	void descartaEmisorNuevoSiElActivoEnvioHace5Segundos() {
		aplicar(sesion(A, 1, piloto(0, "Ana")));
		reloj.avanzar(Duration.ofSeconds(5));

		assertThat(aplicar(sesion(B, 1, piloto(0, "Intruso")))).isFalse();
		assertThat(aplicar(timing(B, 100, en(0, 0.1)))).isFalse();

		assertThat(sala().auto(0).piloto()).isEqualTo("Ana");
		assertThat(contadores.valor(ContadoresDiagnostico.EMISOR_DUPLICADO)).isEqualTo(2);
	}

	@Test
	void unPaqueteRechazadoNoRenuevaAlEmisor() {
		aplicar(sesion(A, 5, piloto(0, "Ana")));
		reloj.avanzar(Duration.ofSeconds(4));
		assertThat(aplicar(sesion(A, 4, piloto(0, "Ana")))).isFalse();
		reloj.avanzar(Duration.ofSeconds(2));

		assertThat(aplicar(sesion(B, 1, piloto(0, "Beto")))).isTrue();
	}

	// ---------- T-39 ----------

	@Test
	void reemplazaEmisorCallado() {
		aplicar(sesion(A, 50, piloto(0, "Ana")));
		reloj.avanzar(Duration.ofSeconds(5).plusMillis(1));

		assertThat(aplicar(sesion(B, 1, piloto(0, "Ana")))).as("su seq arranca de nuevo").isTrue();
		assertThat(aplicar(sesion(A, 51, piloto(0, "Ana")))).as("ahora el duplicado es A").isFalse();
	}

	@Test
	void unTimingTambienReemplazaAlEmisorCallado() {
		aplicar(sesion(A, 1, piloto(0, "Ana")));
		aplicar(timing(A, 90_000, en(0, 0.5)));
		reloj.avanzar(Duration.ofSeconds(6));

		assertThat(aplicar(timing(B, 100, en(0, 0.1)))).as("el ts de B arranca de nuevo").isTrue();
		assertThat(aplicar(timing(A, 90_500, en(0, 0.6)))).isFalse();
	}

	@Test
	void reemplazoBorraTsYCrucesPeroConservaVueltas() {
		aplicar(sesion(A, 1, piloto(0, "Ana"), piloto(1, "Beto")));
		aplicar(timing(A, 90_000, en(0, 0.5), en(1, 0.4)));
		cargarHistorial(1);
		reloj.avanzar(Duration.ofSeconds(6));

		aplicar(timing(B, 100, en(0, 0.1)));

		assertThat(sala().auto(1).ultimoTs()).isNull();
		assertThat(sala().auto(1).cruces()).containsOnlyNulls();
		assertThat(sala().auto(1).vueltas()).hasSize(1);
	}

	@Test
	void trasElReemplazoRigenLosSaltosYLasBajas() {
		aplicar(sesion(A, 1, piloto(0, "Ana")));
		aplicar(timing(A, 90_000, conVueltas(1, 95_000)));
		aplicar(timing(A, 90_500, conVueltas(2, 94_000)));
		reloj.avanzar(Duration.ofSeconds(6));

		aplicar(timing(B, 100, conVueltas(5, 93_000)));
		assertThat(sala().auto(0).vueltas()).as("las perdidas en el silencio van sin tiempo")
				.extracting(Vuelta::numero, Vuelta::tiempo)
				.containsExactly(tuple(2, 94_000), tuple(3, null), tuple(4, null), tuple(5, 93_000));

		aplicar(timing(B, 600, conVueltas(1, 0)));
		aplicar(timing(B, 1100, conVueltas(1, 0)));
		assertThat(sala().auto(0).vueltas()).isEmpty();
	}

	// ---------- T-40 ----------

	@Test
	void reiniciaPorCambioDePista() {
		assertThat(reinicia(conCabecera("monza", "", 2, ""), conCabecera("imola", "", 2, ""))).isTrue();
		assertThat(sala().pista()).isEqualTo("imola");
	}

	@Test
	void reiniciaPorCambioDeLayout() {
		assertThat(reinicia(conCabecera("monza", "", 2, ""), conCabecera("monza", "junior", 2, ""))).isTrue();
	}

	@Test
	void reiniciaPorCambioDeServidor() {
		assertThat(reinicia(conCabecera("monza", "", 2, "uno"), conCabecera("monza", "", 2, "dos"))).isTrue();
	}

	// ---------- T-41 ----------

	@Test
	void reiniciaPorCambioDeTipoEntreValidos() {
		assertThat(reinicia(conCabecera("monza", "", 0, ""), conCabecera("monza", "", 1, ""))).isTrue();
	}

	@Test
	void reiniciaAunquePasePorMenosUnoOServidorVacio() {
		assertThat(reinicia(conCabecera("monza", "", 0, ""), conCabecera("monza", "", -1, ""),
				conCabecera("monza", "", 1, ""))).as("práctica, -1, qualy").isTrue();
	}

	@Test
	void reiniciaAlPasarDeUnServidorAOtroConUnoVacioEnElMedio() {
		assertThat(reinicia(conCabecera("monza", "", 2, "uno"), conCabecera("monza", "", 2, ""),
				conCabecera("monza", "", 2, "dos"))).isTrue();
	}

	@Test
	void noReiniciaDeMenosUnoATipoReal() {
		assertThat(reinicia(conCabecera("monza", "", -1, ""), conCabecera("monza", "", 2, ""))).isFalse();
	}

	@Test
	void noReiniciaDeServidorVacioAServidor() {
		assertThat(reinicia(conCabecera("monza", "", 2, ""), conCabecera("monza", "", 2, "uno"))).isFalse();
	}

	// ---------- T-42 ----------

	@Test
	void reinicioSeEvaluaConLaPrimeraParteDeLaRonda() {
		aplicar(sesion(A, 1, piloto(5, "Viejo")));

		aplicar(new PaqueteSesion(CLAVE, A, 11, 1, 2, "imola", "", 2, "", List.of(piloto(1, "Beto"))));
		assertThat(sala().indices()).as("la parte 1 llegó primero y ya reinició").containsExactly(1);

		aplicar(new PaqueteSesion(CLAVE, A, 10, 0, 2, "imola", "", 2, "", List.of(piloto(0, "Ana"))));
		assertThat(sala().indices()).as("la parte 0 no vuelve a reiniciar").containsExactly(0, 1);
	}

	@Test
	void reinicioConservaCodigoYClave() {
		aplicar(sesion(A, 1, piloto(0, "Ana")));
		Sala antes = sala();

		aplicar(cabecera(A, 2, "imola", "", 2, "", piloto(0, "Ana")));

		assertThat(sala()).isSameAs(antes);
		assertThat(sala().codigo()).isEqualTo("0123456789abcdef");
		assertThat(sala().clave()).isEqualTo(CLAVE);
	}

	// ---------- T-43 ----------

	@ParameterizedTest
	@ValueSource(ints = { 3, 4, 5, 6 })
	void rechazaTipoTresASeis(int tipo) {
		assertThat(aplicar(cabecera(A, 1, "monza", "", tipo, "", piloto(0, "Ana")))).isFalse();

		assertThat(registro.cantidad()).as("no crea sala").isZero();
		assertThat(contadores.valor(ContadoresDiagnostico.TIPO_NO_SOPORTADO)).isEqualTo(1);
	}

	@ParameterizedTest
	@ValueSource(ints = { -2, 7, 99 })
	void rechazaTipoFueraDeRango(int tipo) {
		aplicar(sesion(A, 1, piloto(0, "Ana")));

		assertThat(aplicar(cabecera(A, 2, "monza", "", tipo, "", piloto(0, "Otro")))).isFalse();

		assertThat(sala().auto(0).piloto()).isEqualTo("Ana");
		assertThat(sala().tipo()).isEqualTo(2);
		assertThat(contadores.valor(ContadoresDiagnostico.TIPO_NO_SOPORTADO)).isEqualTo(1);
	}

	@Test
	void tipoNoSoportadoPausaLosTiming() {
		aplicar(sesion(A, 1, piloto(0, "Ana")));
		aplicar(timing(A, 1000, en(0, 0.5)));
		aplicar(cabecera(A, 2, "monza", "", 3, "", piloto(0, "Ana")));

		assertThat(aplicar(timing(A, 1500, en(0, 0.9)))).isFalse();
		assertThat(sala().auto(0).ultimoTiming().spline()).as("conserva la última foto").isEqualTo(0.5);
		assertThat(contadores.valor(ContadoresDiagnostico.TIPO_NO_SOPORTADO)).isEqualTo(2);

		aplicar(sesion(A, 3, piloto(0, "Ana")));
		assertThat(aplicar(timing(A, 2000, en(0, 0.9)))).isTrue();
	}

	// ---------- T-44 ----------

	@Test
	void guardaLaIpDelUltimoPaqueteAceptado() {
		aplicar(sesion(A, 1, piloto(0, "Ana")));
		assertThat(sala().ipEmisor()).isEqualTo("203.0.113.7");

		registro.aplicar(new PaqueteRecibido(sesion(A, 2, piloto(0, "Ana")),
				new InetSocketAddress("198.51.100.1", 40000)));
		assertThat(sala().ipEmisor()).isEqualTo("198.51.100.1");

		registro.aplicar(new PaqueteRecibido(sesion(A, 1, piloto(0, "Ana")),
				new InetSocketAddress("192.0.2.9", 40000)));
		assertThat(sala().ipEmisor()).as("un rechazado no la cambia").isEqualTo("198.51.100.1");
	}

	// -- fin de los tests --

	private record Cabecera(String pista, String layout, int tipo, String servidor) {
	}

	private static Cabecera conCabecera(String pista, String layout, int tipo, String servidor) {
		return new Cabecera(pista, layout, tipo, servidor);
	}

	/**
	 * Manda las cabeceras en orden, cada una como parte 0 de 2 con un piloto distinto. Sin reinicio,
	 * los pilotos anteriores siguen en el plantel.
	 */
	private boolean reinicia(Cabecera... cabeceras) {
		for (int k = 0; k < cabeceras.length; k++) {
			Cabecera c = cabeceras[k];
			assertThat(aplicar(new PaqueteSesion(CLAVE, A, 10L * (k + 1), 0, 2, c.pista(), c.layout(), c.tipo(),
					c.servidor(), List.of(piloto(k, "P" + k))))).isTrue();
		}
		return sala().indices().equals(List.of(cabeceras.length - 1));
	}

	/** El historial lo llenan las ramas 5 y 6; acá se carga a mano. */
	private void cargarHistorial(int i) {
		sala().auto(i).vueltas().add(new Vuelta(1, 90_000, 1000, false));
		sala().auto(i).cruces()[0] = new Cruce(0, 500);
	}

	private boolean aplicar(Paquete paquete) {
		return registro.aplicar(new PaqueteRecibido(paquete, ORIGEN));
	}

	private Sala sala() {
		return registro.porClave(CLAVE).orElseThrow();
	}

	private static AutoSesion piloto(int i, String nombre) {
		return new AutoSesion(i, nombre, "tcr", "");
	}

	/** Sesion de un solo datagrama: monza, carrera, sin servidor. */
	private static PaqueteSesion sesion(String emisor, long seq, AutoSesion... autos) {
		return cabecera(emisor, seq, "monza", "", 2, "", autos);
	}

	private static PaqueteSesion cabecera(String emisor, long seq, String pista, String layout, int tipo,
			String servidor, AutoSesion... autos) {
		return new PaqueteSesion(CLAVE, emisor, seq, null, null, pista, layout, tipo, servidor, Arrays.asList(autos));
	}

	private static PaqueteSesion parte(String emisor, long seq, int parte, int partes, AutoSesion... autos) {
		return new PaqueteSesion(CLAVE, emisor, seq, parte, partes, "monza", "", 2, "", Arrays.asList(autos));
	}

	private static AutoTiming en(int i, double spline) {
		return new AutoTiming(i, 1, 1, 0, spline, 0.0, 0.0, 100.0, 1000, 0, 0, false, true);
	}

	private static AutoTiming conVueltas(int vueltas, int ultima) {
		return new AutoTiming(0, 1, 1, vueltas, 0.5, 0.0, 0.0, 100.0, 1000, ultima, 0, false, true);
	}

	private static PaqueteTiming timing(String emisor, long ts, AutoTiming... autos) {
		return new PaqueteTiming(CLAVE, emisor, ts, null, null, ts, List.of(autos));
	}
}

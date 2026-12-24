package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import ac.livetiming.publicacion.AutoEstado;
import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;
import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;
import tools.jackson.databind.json.JsonMapper;

/** La foto de una sala y su estado (RB-15, RB-16). */
class FotoTest {

	private static final String CLAVE = "0123456789abcdeffedcba9876543210";
	private static final String CODIGO = "0123456789abcdef";
	private static final String IP = "203.0.113.7";
	private static final InetSocketAddress ORIGEN = new InetSocketAddress(IP, 50000);

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final RegistroSalas registro = new RegistroSalas(contadores, reloj);
	private long seq;

	// ---------- T-63 ----------

	@Test
	void activaMenosDe3Segundos() {
		sesion("Ana");
		assertThat(estado()).isEqualTo(EstadoSala.Estado.ACTIVA);

		avanzar(2999);

		assertThat(estado()).isEqualTo(EstadoSala.Estado.ACTIVA);
	}

	@Test
	void sinDatosEntre3SegundosY2Minutos() {
		sesion("Ana");
		avanzar(3000);
		assertThat(estado()).isEqualTo(EstadoSala.Estado.SIN_DATOS);

		avanzar(116_999);

		assertThat(estado()).isEqualTo(EstadoSala.Estado.SIN_DATOS);
	}

	@Test
	void finalizadaEntre2Y10Minutos() {
		sesion("Ana");
		avanzar(120_000);
		assertThat(estado()).isEqualTo(EstadoSala.Estado.FINALIZADA);

		avanzar(479_999);

		assertThat(estado()).isEqualTo(EstadoSala.Estado.FINALIZADA);
	}

	// ---------- T-64 ----------

	@Test
	void paqueteAceptadoVuelveAActivaSinReiniciar() {
		sesion("Ana", "Beto");
		timing(1000, auto(0, 3, 0.5, 0, 90_000));
		avanzar(10_000);
		assertThat(estado()).isEqualTo(EstadoSala.Estado.SIN_DATOS);

		timing(11_000, auto(0, 3, 0.6, 0, 90_000));

		assertThat(estado()).isEqualTo(EstadoSala.Estado.ACTIVA);
		assertThat(sala().indices()).containsExactly(0, 1);
		assertThat(sala().auto(0).historial().vueltasContadas()).isEqualTo(3);
	}

	@Test
	void salaFinalizadaConservaSuCodigo() {
		sesion("Ana");
		Sala original = sala();
		avanzar(300_000);
		assertThat(estado()).isEqualTo(EstadoSala.Estado.FINALIZADA);

		String otraClave = CODIGO + "0000000000000000";
		aplicar(new PaqueteSesion(otraClave, "bbbbbbbb", 1, null, null, "monza", "gp", 2, "",
				List.of(new AutoSesion(0, "Otro", "tcr", ""))));

		assertThat(registro.porCodigo(CODIGO)).containsSame(original);
		assertThat(contadores.valor(ContadoresDiagnostico.CODIGO_DUPLICADO)).isEqualTo(1);
	}

	// ---------- T-65 ----------

	@Test
	void marcaViejoElAutoSinActualizarHaceMasDe1500ms() {
		sesion("Ana", "Beto");
		assertThat(foto().autos()).as("sin ningún timing").extracting(AutoEstado::viejo).containsExactly(true, true);
		timing(1000, auto(0, 1, 0.5, 0, 0), auto(1, 1, 0.4, 0, 0));
		avanzar(1500);
		assertThat(foto().autos()).extracting(AutoEstado::viejo).containsExactly(false, false);

		timing(2500, auto(0, 1, 0.6, 0, 0));
		avanzar(1);

		assertThat(foto().autos()).extracting(AutoEstado::viejo).containsExactly(false, true);
	}

	@Test
	void ultimaYMejorSalenDelJuego() {
		sesion("Ana", "Beto");
		timing(1000, auto(0, 3, 0.5, 91_000, 89_000), auto(1, 0, 0.4, 0, 0));

		assertThat(foto().autos())
				.extracting(AutoEstado::piloto, AutoEstado::vueltas, AutoEstado::ultima, AutoEstado::mejor)
				.containsExactly(tuple("Ana", 3, 91_000, 89_000), tuple("Beto", 0, null, null));
	}

	@Test
	void laCabeceraLlevaLoUltimoConDatoYElTipoConfirmado() {
		sesion("Ana");
		aplicar(new PaqueteSesion(CLAVE, "aaaaaaaa", ++seq, null, null, null, null, -1, "",
				List.of(new AutoSesion(0, "Ana", "tcr", ""))));

		EstadoSala foto = foto();

		assertThat(foto).extracting(EstadoSala::codigo, EstadoSala::pista, EstadoSala::layout, EstadoSala::tipo)
				.containsExactly(CODIGO, "monza", "gp", 2);
		assertThat(foto.sinDatosMs()).as("activa").isNull();
		avanzar(4200);
		assertThat(foto().sinDatosMs()).isEqualTo(4200L);
	}

	// ---------- T-65b ----------

	@Test
	void laFotoDeCarreraLlevaLosGaps() {
		sesion("Ana", "Beto", "Ciro");
		// Desde el inicio de la vuelta 1, de a 0,05 cada 500 ms: Beto va 500 ms atrás y Ciro, sin vuelta completa.
		for (int paso = 0; paso <= 8; paso++) {
			timing(paso * 500, auto(0, 1, paso * 0.05, 0, 0));
			timing(paso * 500 + 500, auto(1, 1, paso * 0.05, 0, 0));
		}
		timing(5000, auto(2, 0, 0.1, 0, 0));

		assertThat(foto().autos())
				.extracting(AutoEstado::piloto, AutoEstado::gapLider, AutoEstado::intervalo, AutoEstado::vueltasDoblado)
				.containsExactly(tuple("Ana", null, null, null), tuple("Beto", 500, 500, null),
						tuple("Ciro", null, null, null));
	}

	// ---------- T-65c ----------

	@Test
	void cambioDePilotoNoPublicaDatosDelAnterior() {
		sesion("Ana");
		timing(1000, auto(0, 3, 0.5, 91_000, 89_000));

		sesion("Otro");

		assertThat(foto().autos()).singleElement()
				.extracting(AutoEstado::piloto, AutoEstado::vueltas, AutoEstado::ultima, AutoEstado::mejor,
						AutoEstado::viejo)
				.containsExactly("Otro", null, null, null, true);
	}

	@Test
	void laFotoNoContieneLaClaveNiLaIp() {
		sesion("Ana");
		timing(1000, auto(0, 3, 0.5, 91_000, 89_000));

		String json = JsonMapper.builder().build().writeValueAsString(foto());

		assertThat(json).contains(CODIGO).doesNotContain(CLAVE).doesNotContain(CLAVE.substring(16)).doesNotContain(IP);
	}

	// ---------- T-66 ----------

	@Test
	void marcaMejorGlobalYPersonal() {
		sesion("Ana", "Beto", "Ciro", "Dani");
		timing(1000, auto(0, 3, 0.5, 89_000, 89_000), auto(1, 3, 0.4, 92_000, 89_000), auto(2, 3, 0.3, 90_000, 90_000),
				auto(3, 0, 0.2, 0, 0));

		assertThat(foto().autos())
				.extracting(AutoEstado::piloto, AutoEstado::mejorGlobal, AutoEstado::mejorPersonal)
				.containsExactly(tuple("Ana", true, true), tuple("Beto", true, false), tuple("Ciro", false, true),
						tuple("Dani", false, false));
	}

	@Test
	void mejorGlobalIncluyeAlDesconectado() {
		sesion("Ana", "Beto");
		timing(1000, auto(0, 3, 0.5, 0, 90_000),
				new AutoTiming(1, 2, 2, 3, 0.4, 0.0, 0.0, 0.0, 1000, 0, 89_000, false, false));

		assertThat(foto().autos()).extracting(AutoEstado::piloto, AutoEstado::estado, AutoEstado::mejorGlobal)
				.containsExactly(tuple("Ana", EstadoAuto.EN_PISTA, false), tuple("Beto", EstadoAuto.DESCONECTADO, true));
	}

	// ---------- T-116 ----------

	@Test
	void llevaRitmoYVersion() {
		sesion("Ana", "Beto");
		timing(1000, auto(0, 0, 0.5, 0, 0), auto(1, 0, 0.4, 0, 0));
		AutoEstado sinVueltas = foto().autos().get(0);
		assertThat(sinVueltas.ritmo()).isNull();

		timing(2000, auto(0, 1, 0.1, 90_000, 90_000));
		timing(3000, auto(0, 2, 0.1, 92_000, 90_000));

		AutoEstado ana = foto().autos().get(0);
		assertThat(ana.ritmo()).isEqualTo(91_000);
		assertThat(ana.versionVueltas()).isGreaterThan(sinVueltas.versionVueltas());
		assertThat(foto().autos().get(1).ritmo()).isNull();
	}

	@Test
	void cuentaLosReinicios() {
		sesion("Ana");
		sesion("Ana");
		assertThat(foto().reinicios()).isZero();

		aplicar(new PaqueteSesion(CLAVE, "aaaaaaaa", ++seq, null, null, "spa", "gp", 2, "",
				List.of(new AutoSesion(0, "Ana", "tcr", ""))));

		assertThat(foto().reinicios()).isEqualTo(1);
	}

	// ---------- ayudas ----------

	private EstadoSala.Estado estado() {
		return sala().estado(reloj.instant());
	}

	private EstadoSala foto() {
		return sala().foto(reloj.instant());
	}

	private Sala sala() {
		return registro.porClave(CLAVE).orElseThrow();
	}

	private void avanzar(long ms) {
		reloj.avanzar(Duration.ofMillis(ms));
	}

	private boolean aplicar(Paquete paquete) {
		return registro.aplicar(new PaqueteRecibido(paquete, ORIGEN));
	}

	/** Un sesion de carrera en monza; cada nombre es un auto, desde el 0. */
	private boolean sesion(String... pilotos) {
		AutoSesion[] autos = new AutoSesion[pilotos.length];
		for (int i = 0; i < pilotos.length; i++) {
			autos[i] = new AutoSesion(i, pilotos[i], "tcr", "");
		}
		return aplicar(new PaqueteSesion(CLAVE, "aaaaaaaa", ++seq, null, null, "monza", "gp", 2, "",
				Arrays.asList(autos)));
	}

	private boolean timing(long ts, AutoTiming... autos) {
		return aplicar(new PaqueteTiming(CLAVE, "aaaaaaaa", ++seq, null, null, ts, List.of(autos)));
	}

	private static AutoTiming auto(int i, int vueltas, double spline, int ultima, int mejor) {
		return new AutoTiming(i, i + 1, i + 1, vueltas, spline, 0.0, 0.0, 100.0, 1000, ultima, mejor, false, true);
	}
}

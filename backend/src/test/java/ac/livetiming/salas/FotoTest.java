package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;
import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;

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

	// ---------- ayudas ----------

	private EstadoSala.Estado estado() {
		return sala().estado(reloj.instant());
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

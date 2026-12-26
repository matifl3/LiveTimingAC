package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.publicacion.ResultadoSesion;
import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;
import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;

/** Cuándo guarda una sala el resultado de la sesión que termina (RB-27, RF-16, RF-17, RF-22). */
class SesionAnteriorEnSalaTest {

	private static final String CLAVE = "0123456789abcdeffedcba9876543210";
	private static final String CODIGO = "0123456789abcdef";
	private static final InetSocketAddress ORIGEN = new InetSocketAddress("203.0.113.7", 50000);

	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final RegistroSalas registro = new RegistroSalas(new ContadoresDiagnostico(), reloj);
	private long seq;
	private long ts;

	@Test
	void guardaLaQualyCuandoEmpiezaLaCarrera() {
		sesion("monza", "s1", 1, "Ana", "Beto");
		timing(corre(0, 5, 90), corre(1, 3, 90));
		assertThat(tick().anterior()).isZero();

		sesion("monza", "s1", 2, "Ana", "Beto");

		assertThat(tick().anterior()).isEqualTo(1);
		assertThat(guardado().tipo()).isEqualTo(1);
		assertThat(guardado().autos()).extracting(ResultadoSesion.Auto::vueltas).containsExactly(5, 3);
	}

	@Test
	void guardaTambienPorCambioDePistaYDeServidor() {
		correr();
		sesion("spa", "s1", 2, "Ana", "Beto");
		assertThat(guardado().pista()).isEqualTo("monza");

		timing(corre(0, 2, 90), corre(1, 2, 90));
		tick();
		sesion("spa", "s2", 2, "Ana", "Beto");

		assertThat(tick().anterior()).isEqualTo(2);
		assertThat(guardado().pista()).isEqualTo("spa");
	}

	@Test
	void unaSesionSinVueltasNoReemplazaLaGuardada() {
		correr();
		sesion("spa", "s1", 0, "Ana", "Beto");
		timing(corre(0, 0, 90), corre(1, 0, 90));
		tick();
		sesion("spa", "s1", 1, "Ana", "Beto");

		assertThat(tick().anterior()).isEqualTo(1);
		assertThat(guardado().pista()).isEqualTo("monza");
	}

	@Test
	void unaNuevaLargadaGuardaLaCarreraAnterior() {
		correr();

		volverALaGrilla();

		assertThat(tick().anterior()).isEqualTo(1);
		assertThat(guardado().autos()).extracting(ResultadoSesion.Auto::vueltas).containsExactly(5, 4);
		assertThat(sala().largada()).isEqualTo(Largada.EN_GRILLA);
		assertThat(tick().anterior()).as("una sola vez").isEqualTo(1);
	}

	@Test
	void unDesconectadoQueVuelveDespuesDeLaNuevaLargadaNoGuardaDeNuevo() {
		sesion("monza", "s1", 2, "Ana", "Beto");
		timing(corre(0, 5, 90), ido(1, 4));
		tick();
		timing(corre(0, 0, 0), ido(1, 4));
		tick();
		timing(corre(0, 0, 0), ido(1, 4));
		assertThat(tick().anterior()).isEqualTo(1);

		timing(corre(0, 0, 0), corre(1, 0, 0));
		tick();
		timing(corre(0, 0, 0), corre(1, 0, 0));

		assertThat(tick().anterior()).isEqualTo(1);
		assertThat(guardado().autos()).extracting(ResultadoSesion.Auto::vueltas).containsExactly(5, 4);
	}

	@Test
	void laBajaDeUnSoloAutoNoGuardaNada() {
		correr();
		timing(corre(0, 0, 0), corre(1, 4, 90));
		tick();
		timing(corre(0, 0, 0), corre(1, 4, 90));

		assertThat(tick().anterior()).isZero();
	}

	@Test
	void enPracticaUnaBajaDeTodosNoEsUnaLargada() {
		sesion("monza", "s1", 0, "Ana", "Beto");
		timing(corre(0, 5, 90), corre(1, 4, 90));
		tick();

		volverALaGrilla();

		assertThat(tick().anterior()).isZero();
	}

	@Test
	void siElJuegoBorraLasVueltasAntesDelCambioValeLoDeAntes() {
		sesion("monza", "s1", 1, "Ana", "Beto");
		timing(corre(0, 5, 90), corre(1, 4, 90));
		tick();
		volverALaGrilla();
		reloj.avanzar(Duration.ofMillis(9_000));
		tick();

		sesion("monza", "s1", 2, "Ana", "Beto");

		assertThat(guardado().autos()).extracting(ResultadoSesion.Auto::vueltas).containsExactly(5, 4);
	}

	@Test
	void unTipoNoSoportadoNoGuardaHastaLaSesionSiguiente() {
		correr();
		sesion("monza", "s1", 4, "Ana", "Beto");
		assertThat(tick().anterior()).isZero();

		sesion("monza", "s1", 0, "Ana", "Beto");

		assertThat(tick().anterior()).isEqualTo(1);
	}

	@Test
	void alBorrarseLaSalaSeVaElResultado() {
		correr();
		sesion("spa", "s1", 2, "Ana", "Beto");
		assertThat(tick().anterior()).isEqualTo(1);

		reloj.avanzar(Duration.ofMinutes(10));
		registro.borrarVencidas();
		sesion("spa", "s1", 2, "Ana", "Beto");

		assertThat(tick().anterior()).isZero();
		assertThat(guardado()).isNull();
	}

	@Test
	void lasVueltasDeLaQualyQueSiguenLlegandoNoSonDeLaCarrera() {
		sesion("monza", "s1", 1, "Ana", "Beto");
		timing(corre(0, 5, 90), corre(1, 4, 90));
		tick();
		// El tipo cambia antes de que el juego borre las vueltas.
		sesion("monza", "s1", 2, "Ana", "Beto");
		timing(corre(0, 5, 90), corre(1, 4, 90));
		tick();

		volverALaGrilla();

		assertThat(tick().anterior()).isEqualTo(1);
		assertThat(guardado().tipo()).isEqualTo(1);
	}

	@Test
	void unDesconectadoConVueltasViejasQueVuelveEnLaPrimeraVueltaNoGuardaDeNuevo() {
		sesion("monza", "s1", 2, "Ana", "Beto");
		timing(corre(0, 5, 90), ido(1, 4));
		tick();
		timing(corre(0, 0, 0), ido(1, 4));
		tick();
		timing(corre(0, 0, 0), ido(1, 4));
		assertThat(tick().anterior()).isEqualTo(1);
		// Ya largaron y el juego sigue mandando las vueltas viejas de Beto.
		timing(corre(0, 0, 90), ido(1, 4));
		tick();

		timing(corre(0, 0, 90), corre(1, 0, 0));
		tick();
		timing(corre(0, 0, 90), corre(1, 0, 0));

		assertThat(tick().anterior()).isEqualTo(1);
		assertThat(guardado().autos()).extracting(ResultadoSesion.Auto::vueltas).containsExactly(5, 4);
	}

	@Test
	void siSeVanLosDemasUnaBajaViejaNoEsUnaNuevaLargada() {
		correr();
		timing(corre(0, 0, 0), corre(1, 5, 90));
		tick();
		timing(corre(0, 0, 0), corre(1, 5, 90));
		tick();
		timing(corre(0, 0, 0), corre(1, 6, 90));
		tick();

		timing(corre(0, 0, 0), ido(1, 6));

		assertThat(tick().anterior()).isZero();
		assertThat(sala().auto(1).vueltas()).isNotEmpty();
	}

	@Test
	void unaBajaViejaNoImpideVerLaNuevaLargadaDeLosDemas() {
		correr();
		timing(corre(0, 0, 0), corre(1, 5, 90));
		tick();
		timing(corre(0, 0, 0), corre(1, 5, 90));
		tick();

		volverALaGrilla();

		assertThat(tick().anterior()).isEqualTo(1);
	}

	@Test
	void unaCarreraVueltaALargarSinVueltasConservaElResultado() {
		sesion("monza", "s1", 2, "Ana", "Beto");
		timing(corre(0, 5, 90), ido(1, 4));
		tick();
		timing(corre(0, 0, 0), ido(1, 4));
		tick();
		timing(corre(0, 0, 0), ido(1, 4));
		assertThat(tick().anterior()).isEqualTo(1);
		reloj.avanzar(Duration.ofSeconds(3));
		timing(corre(0, 0, 90), ido(1, 4));
		tick();

		sesion("monza", "s1", 0, "Ana", "Beto");

		assertThat(tick().anterior()).isEqualTo(1);
		assertThat(guardado().autos()).extracting(ResultadoSesion.Auto::vueltas).containsExactly(5, 4);
	}

	// ---------- ayudas ----------

	private void correr() {
		sesion("monza", "s1", 2, "Ana", "Beto");
		timing(corre(0, 5, 90), corre(1, 4, 90));
		tick();
	}

	/** Dos veces, que es lo que confirma la baja (RB-13). */
	private void volverALaGrilla() {
		timing(corre(0, 0, 0), corre(1, 0, 0));
		tick();
		timing(corre(0, 0, 0), corre(1, 0, 0));
		tick();
	}

	private EstadoSala tick() {
		return registro.fotos().get(CODIGO);
	}

	private Sala sala() {
		return registro.porClave(CLAVE).orElseThrow();
	}

	private ResultadoSesion guardado() {
		return sala().anterior();
	}

	private void aplicar(Paquete paquete) {
		registro.aplicar(new PaqueteRecibido(paquete, ORIGEN));
	}

	private void sesion(String pista, String servidor, int tipo, String... pilotos) {
		List<AutoSesion> autos = new ArrayList<>();
		for (String piloto : pilotos) {
			autos.add(new AutoSesion(autos.size(), piloto, "tcr", ""));
		}
		aplicar(new PaqueteSesion(CLAVE, "aaaaaaaa", ++seq, null, null, pista, "gp", tipo, servidor, autos));
	}

	private void timing(AutoTiming... autos) {
		ts += 500;
		aplicar(new PaqueteTiming(CLAVE, "aaaaaaaa", ++seq, null, null, ts, List.of(autos)));
	}

	private static AutoTiming corre(int i, int vueltas, double vel) {
		return new AutoTiming(i, i + 1, i + 1, vueltas, 0.5, 0.0, 0.0, vel, 1000, 0, 90_000 + i, false, true);
	}

	private static AutoTiming ido(int i, int vueltas) {
		return new AutoTiming(i, i + 1, i + 1, vueltas, 0.5, 0.0, 0.0, 0.0, 1000, 0, 0, false, false);
	}
}

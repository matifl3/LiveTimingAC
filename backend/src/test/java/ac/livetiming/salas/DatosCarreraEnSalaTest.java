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

/** Los datos de carrera dentro de una sala (rama 14). */
class DatosCarreraEnSalaTest {

	private static final String CLAVE = "0123456789abcdeffedcba9876543210";
	private static final InetSocketAddress ORIGEN = new InetSocketAddress("203.0.113.7", 50000);

	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final RegistroSalas registro = new RegistroSalas(new ContadoresDiagnostico(), reloj);
	private long seq;
	private long ts;

	@Test
	void laReferenciaEsElOrdenDeLargada() {
		sesion("monza", 2, "Ana", "Beto");
		timing(grilla(0, 2), grilla(1, 1));
		tick();
		assertThat(referencias()).containsExactly(2, 1);

		// Se mueven de a poco: ya no se pisa el orden de la grilla.
		timing(corre(0, 1, 0, 20), corre(1, 2, 0, 20));
		tick();
		timing(corre(0, 1, 0, 90), corre(1, 2, 0, 90));
		tick();

		assertThat(referencias()).containsExactly(2, 1);
		assertThat(sala().largada()).isEqualTo(Largada.VISTA);
	}

	@Test
	void sinLargadaVistaEsElPrimerOrdenDeCadaUno() {
		sesion("monza", 2, "Ana", "Beto");
		timing(corre(0, 1, 3, 90), corre(1, 2, 3, 90));
		tick();
		timing(corre(0, 2, 4, 90), corre(1, 1, 4, 90));
		tick();

		assertThat(referencias()).containsExactly(1, 2);
		assertThat(sala().largada()).isEqualTo(Largada.NO_VISTA);
	}

	@Test
	void lasParadasSeCuentanDespuesDeLaLargada() {
		largar();
		timing(boxes(0, 1, 1), corre(1, 2, 1, 90));

		assertThat(sala().auto(0).carrera().paradas()).isEqualTo(1);
	}

	@Test
	void enPracticaNoHayLargadaNiParadas() {
		sesion("monza", 0, "Ana", "Beto");
		timing(corre(0, 1, 1, 90), corre(1, 2, 1, 90));
		tick();
		timing(boxes(0, 1, 1), corre(1, 2, 1, 90));
		tick();

		assertThat(sala().largada()).isEqualTo(Largada.DESCONOCIDA);
		assertThat(referencias()).containsExactly(null, null);
		assertThat(sala().auto(0).carrera().paradas()).isZero();
		assertThat(sala().auto(0).carrera().velocidadMaxima()).isEqualTo(90);
	}

	@Test
	void unReinicioDeSalaBorraTodo() {
		largar();
		timing(boxes(0, 1, 1));

		sesion("spa", 2, "Ana", "Beto");

		assertThat(sala().largada()).isEqualTo(Largada.DESCONOCIDA);
		assertThat(sala().auto(0).carrera().paradas()).isZero();
		assertThat(sala().auto(0).carrera().velocidadMaxima()).isNull();
	}

	@Test
	void otroPilotoEnElLugarEmpiezaDeCero() {
		largar();
		timing(boxes(0, 1, 1), boxes(1, 2, 1));

		sesion("monza", 2, "Ana", "Carla");

		assertThat(sala().auto(0).carrera().paradas()).isEqualTo(1);
		assertThat(sala().auto(1).carrera().paradas()).isZero();
		assertThat(sala().auto(1).carrera().referencia()).isNull();
	}

	@Test
	void unaBajaDeVueltasConfirmadaEmpiezaDeCeroEseAuto() {
		largar();
		timing(corre(0, 1, 5, 90), corre(1, 2, 5, 90));
		timing(boxes(0, 1, 5), boxes(1, 2, 5));

		timing(corre(0, 1, 1, 90), corre(1, 2, 5, 90));
		timing(corre(0, 1, 1, 90), corre(1, 2, 5, 90));

		assertThat(sala().auto(0).carrera().paradas()).isZero();
		assertThat(sala().auto(1).carrera().paradas()).isEqualTo(1);
	}

	@Test
	void alVolverALaGrillaSeBorraYSeFijaElOrdenNuevo() {
		largar();
		timing(boxes(0, 1, 0), corre(1, 2, 0, 90));
		tick();

		timing(grilla(0, 2), grilla(1, 1));
		tick();

		assertThat(sala().largada()).isEqualTo(Largada.EN_GRILLA);
		assertThat(sala().auto(0).carrera().paradas()).isZero();
		assertThat(sala().auto(0).carrera().velocidadMaxima()).isNull();
		assertThat(referencias()).containsExactly(2, 1);
	}

	@Test
	void unEmisorNuevoDejaLaParadaAbiertaSinTiempo() {
		largar();
		timing(boxes(0, 1, 1), corre(1, 2, 1, 90));
		reloj.avanzar(Duration.ofSeconds(6));

		ts = 0;
		aplicar(new PaqueteTiming(CLAVE, "bbbbbbbb", ++seq, null, null, 100, List.of(boxes(0, 1, 1))));

		assertThat(sala().auto(0).carrera().paradas()).isEqualTo(1);
		assertThat(sala().auto(0).carrera().duracionParada()).isNull();
	}

	// ---------- ayudas ----------

	/** Ana primera y Beto segundo en la grilla, y ya corriendo. */
	private void largar() {
		sesion("monza", 2, "Ana", "Beto");
		timing(grilla(0, 1), grilla(1, 2));
		tick();
		timing(corre(0, 1, 0, 90), corre(1, 2, 0, 90));
		tick();
	}

	private List<Integer> referencias() {
		return Arrays.asList(sala().auto(0).carrera().referencia(), sala().auto(1).carrera().referencia());
	}

	private Sala sala() {
		return registro.porClave(CLAVE).orElseThrow();
	}

	private void tick() {
		registro.fotos();
	}

	private void aplicar(Paquete paquete) {
		registro.aplicar(new PaqueteRecibido(paquete, ORIGEN));
	}

	private void sesion(String pista, int tipo, String... pilotos) {
		AutoSesion[] autos = new AutoSesion[pilotos.length];
		for (int i = 0; i < pilotos.length; i++) {
			autos[i] = new AutoSesion(i, pilotos[i], "tcr", "");
		}
		aplicar(new PaqueteSesion(CLAVE, "aaaaaaaa", ++seq, null, null, pista, "gp", tipo, "",
				Arrays.asList(autos)));
	}

	private void timing(AutoTiming... autos) {
		ts += 500;
		aplicar(new PaqueteTiming(CLAVE, "aaaaaaaa", ++seq, null, null, ts, List.of(autos)));
	}

	private static AutoTiming grilla(int i, int posVivo) {
		return corre(i, posVivo, 0, 0);
	}

	private static AutoTiming corre(int i, int posVivo, int vueltas, double vel) {
		return new AutoTiming(i, posVivo, posVivo, vueltas, 0.5, 0.0, 0.0, vel, 1000, 0, 0, false, true);
	}

	private static AutoTiming boxes(int i, int posVivo, int vueltas) {
		return new AutoTiming(i, posVivo, posVivo, vueltas, 0.5, 0.0, 0.0, 60.0, 1000, 0, 0, true, true);
	}
}

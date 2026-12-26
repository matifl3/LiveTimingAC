package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.publicacion.PublicadorEstado;
import ac.livetiming.publicacion.ResultadoSesion;
import ac.livetiming.publicacion.VueltasSala;
import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;
import ac.livetiming.recepcion.EmisorAcks;
import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;

/** El Tick: borra las salas vencidas y publica las fotos (RB-15, RB-17, RB-21). El Tick se procesa a mano (C11). */
class TickTest {

	private static final String CLAVE = "0123456789abcdeffedcba9876543210";
	private static final String CODIGO = "0123456789abcdef";
	private static final InetSocketAddress ORIGEN = new InetSocketAddress("203.0.113.7", 50000);

	private record Envio(String codigo, Object mensaje) {
	}

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final RegistroSalas registro = new RegistroSalas(contadores, reloj);
	private final List<Envio> envios = new ArrayList<>();
	private boolean falla;
	private final PublicadorEstado publicador = new PublicadorEstado((codigo, mensaje) -> {
		if (falla) {
			throw new IllegalStateException("sin broker");
		}
		envios.add(new Envio(codigo, mensaje));
	}, reloj, contadores);
	private final ProcesadorPaquetes procesador = new ProcesadorPaquetes(contadores, registro, publicador,
			new EmisorAcks(contadores, reloj));
	private long seq;

	// ---------- T-67 ----------

	@Test
	void borraLaSalaALos10Minutos() {
		sesion();
		avanzar(599_999);
		tick();
		assertThat(registro.porClave(CLAVE)).isPresent();

		avanzar(1);
		tick();

		assertThat(registro.porClave(CLAVE)).isEmpty();
		assertThat(registro.porCodigo(CODIGO)).isEmpty();
	}

	@Test
	void paqueteTrasDiezMinutosCreaSalaNueva() {
		sesion();
		Sala anterior = registro.porClave(CLAVE).orElseThrow();
		avanzar(600_000);

		sesion();

		assertThat(registro.porClave(CLAVE)).get().isNotSameAs(anterior);
	}

	@Test
	void publicaInactivaAlBorrar() {
		sesion();
		tick();
		avanzar(600_000);

		tick();
		tick();

		assertThat(envios).filteredOn(envio -> envio.mensaje() == EstadoSala.INACTIVA)
				.extracting(Envio::codigo).containsExactly(CODIGO);
		assertThat(envios.getLast().mensaje()).isSameAs(EstadoSala.INACTIVA);
		assertThat(publicador.foto(CODIGO)).isEmpty();
	}

	@Test
	void publicaInactivaAlCerrarPorDoceHoras() {
		sesion();
		for (int minutos = 9; minutos < 720; minutos += 9) {
			avanzar(540_000);
			sesion();
		}
		tick();
		avanzar(540_000);

		timing(1000);
		tick();

		assertThat(registro.porClave(CLAVE)).isEmpty();
		assertThat(envios.getLast()).isEqualTo(new Envio(CODIGO, EstadoSala.INACTIVA));
	}

	@Test
	void publicaEnElTickDe250ms() throws Exception {
		Scheduled programado = ProcesadorPaquetes.class.getDeclaredMethod("programarTick")
				.getAnnotation(Scheduled.class);
		assertThat(programado.fixedDelay()).isEqualTo(250);
		procesador.programarTick();
		assertThat(procesador.pendientes()).isEqualTo(1);
		sesion();

		tick();

		assertThat(envios).extracting(Envio::codigo).containsExactly(CODIGO);
	}

	// ---------- T-68 ----------

	@Test
	void publicaSoloSiCambioLaFoto() {
		sesion();
		tick();
		tick();
		assertThat(envios).hasSize(1);

		timing(1000);
		tick();
		avanzar(100);
		tick();

		assertThat(envios).hasSize(2);
	}

	@Test
	void publicaCadaSegundoMientrasEstaSinDatos() {
		sesion();
		tick();
		avanzar(3000);
		tick();
		assertThat(envios).hasSize(2);

		for (int paso = 0; paso < 8; paso++) {
			avanzar(250);
			tick();
		}

		assertThat(envios).hasSize(4);
		assertThat(envios.getLast().mensaje()).isInstanceOfSatisfying(EstadoSala.class,
				foto -> assertThat(foto.sinDatosMs()).isEqualTo(5000L));
		avanzar(115_000);
		tick();
		avanzar(30_000);
		tick();
		assertThat(envios).as("finalizada se avisa una sola vez").hasSize(5);
		assertThat(publicador.foto(CODIGO)).get().extracting(EstadoSala::sinDatosMs)
				.as("REST no queda congelado").isEqualTo(150_000L);
	}

	@Test
	void laFotoSeActualizaEnElTickSiguienteAUnPaquete() {
		sesion();
		assertThat(publicador.foto(CODIGO)).isEmpty();
		tick();
		timing(1000);
		assertThat(publicador.foto(CODIGO).orElseThrow().autos().getFirst().vueltas()).isNull();

		tick();

		assertThat(publicador.foto(CODIGO).orElseThrow().autos().getFirst().vueltas()).isEqualTo(1);
	}

	@Test
	void unFalloAlPublicarSeCuentaYNoCortaElHilo() {
		falla = true;
		sesion();
		tick();
		assertThat(contadores.valor(ContadoresDiagnostico.ERRORES_PUBLICACION)).isEqualTo(1);
		assertThat(publicador.foto(CODIGO)).isPresent();
		tick();
		assertThat(contadores.valor(ContadoresDiagnostico.ERRORES_PUBLICACION)).as("sin reintento").isEqualTo(1);

		falla = false;
		timing(1000);
		tick();

		assertThat(envios).hasSize(1);
	}

	// ---------- T-117 ----------

	@Test
	void publicaLasVueltasDeLosAutosConHistorialYNombre() {
		plantel("Ana", "Beto", "Ciro", "");
		vueltas(0, 0, 0, 2, 3);
		// Beto se queda sin vueltas; Ciro pierde el nombre y el cuarto nunca lo tuvo.
		vueltas(1, 90_000, 0, 2, 3);
		plantel("Ana", "Beto", "", "");
		tick();

		VueltasSala sala = publicador.vueltas(CODIGO).orElseThrow();
		assertThat(sala).extracting(VueltasSala::codigo, VueltasSala::pista, VueltasSala::layout, VueltasSala::tipo)
				.containsExactly(CODIGO, "monza", "gp", 2);
		assertThat(sala.autos()).extracting(VueltasSala.Auto::i, VueltasSala.Auto::piloto, VueltasSala.Auto::mediana)
				.containsExactly(tuple(0, "Ana", 90_000), tuple(2, "Ciro", 90_000));
	}

	@Test
	void laCopiaDeLasVueltasNoCambiaConMasPaquetes() {
		plantel("Ana");
		vueltas(0, 0, 0);
		vueltas(1, 90_000, 0);
		tick();
		VueltasSala.Auto antes = publicador.vueltas(CODIGO).orElseThrow().autos().get(0);

		tick();
		assertThat(publicador.vueltas(CODIGO).orElseThrow().autos().get(0).vueltas())
				.as("sin cambios no se vuelve a copiar").isSameAs(antes.vueltas());

		vueltas(2, 92_000, 0);
		assertThat(antes.vueltas()).hasSize(1);
		tick();

		VueltasSala.Auto despues = publicador.vueltas(CODIGO).orElseThrow().autos().get(0);
		assertThat(despues.vueltas())
				.extracting(VueltasSala.Vuelta::numero, VueltasSala.Vuelta::tiempo, VueltasSala.Vuelta::boxes,
						VueltasSala.Vuelta::cuenta)
				.containsExactly(tuple(1, 90_000, false, true), tuple(2, 92_000, false, true));
		assertThat(despues.version()).isGreaterThan(antes.version());
	}

	@Test
	void lasVueltasYaEstanCuandoSaleLaFoto() {
		List<Boolean> estaban = new ArrayList<>();
		PublicadorEstado[] otro = new PublicadorEstado[1];
		otro[0] = new PublicadorEstado((codigo, mensaje) -> estaban.add(otro[0].vueltas(codigo).isPresent()), reloj,
				contadores);
		plantel("Ana");

		new ProcesadorPaquetes(contadores, registro, otro[0], new EmisorAcks(contadores, reloj)).procesar(new Tick());

		assertThat(estaban).containsExactly(true);
	}

	@Test
	void elResultadoAnteriorYaEstaCuandoSaleLaFotoQueLoAnuncia() {
		List<String> pares = new ArrayList<>();
		PublicadorEstado[] otro = new PublicadorEstado[1];
		otro[0] = new PublicadorEstado((codigo, mensaje) -> pares.add(((EstadoSala) mensaje).anterior() + " "
				+ otro[0].anterior(codigo).map(ResultadoSesion::numero).orElse(0)), reloj, contadores);
		ProcesadorPaquetes conOtro = new ProcesadorPaquetes(contadores, registro, otro[0],
				new EmisorAcks(contadores, reloj));
		plantel("Ana");
		vueltas(3, 90_000);
		conOtro.procesar(new Tick());
		// Cada confirmación de la baja en su Tick: la nueva largada se descubre al armar las fotos.
		vueltas(0, 90_000);
		conOtro.procesar(new Tick());
		vueltas(0, 90_000);
		conOtro.procesar(new Tick());

		assertThat(pares).startsWith("0 0").endsWith("1 1").allMatch(par -> par.equals("0 0") || par.equals("1 1"));
	}

	@Test
	void sinSalaNoHayVueltas() {
		plantel("Ana");
		tick();
		avanzar(600_000);
		tick();

		assertThat(publicador.vueltas(CODIGO)).isEmpty();
	}

	// ---------- ayudas ----------

	private void plantel(String... pilotos) {
		List<AutoSesion> autos = new ArrayList<>();
		for (int i = 0; i < pilotos.length; i++) {
			autos.add(new AutoSesion(i, pilotos[i], "tcr", ""));
		}
		aplicar(new PaqueteSesion(CLAVE, "aaaaaaaa", ++seq, null, null, "monza", "gp", 2, "", autos));
	}

	/** Un timing con esas vueltas y esa última para el auto 0 y los demás que se pidan. */
	private void vueltas(int vueltas, int ultima, int... autos) {
		List<AutoTiming> datos = new ArrayList<>();
		for (int i : autos.length == 0 ? new int[] { 0 } : autos) {
			datos.add(new AutoTiming(i, 1, 1, vueltas, 0.5, 0.0, 0.0, 100.0, 1000, ultima, 0, false, true));
		}
		aplicar(new PaqueteTiming(CLAVE, "aaaaaaaa", ++seq, null, null, seq, datos));
	}

	private void tick() {
		procesador.procesar(new Tick());
	}

	private void avanzar(long ms) {
		reloj.avanzar(Duration.ofMillis(ms));
	}

	private boolean aplicar(Paquete paquete) {
		return procesador.procesar(new PaqueteRecibido(paquete, ORIGEN));
	}

	private boolean sesion() {
		return aplicar(new PaqueteSesion(CLAVE, "aaaaaaaa", ++seq, null, null, "monza", "gp", 2, "",
				List.of(new AutoSesion(0, "Ana", "tcr", ""))));
	}

	private boolean timing(long ts) {
		return aplicar(new PaqueteTiming(CLAVE, "aaaaaaaa", ++seq, null, null, ts,
				List.of(new AutoTiming(0, 1, 1, 1, 0.5, 0.0, 0.0, 100.0, 1000, 0, 0, false, true))));
	}
}

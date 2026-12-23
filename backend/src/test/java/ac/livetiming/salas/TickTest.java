package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.publicacion.PublicadorEstado;
import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;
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
	private final ProcesadorPaquetes procesador = new ProcesadorPaquetes(contadores, registro, publicador);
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

	// ---------- ayudas ----------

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

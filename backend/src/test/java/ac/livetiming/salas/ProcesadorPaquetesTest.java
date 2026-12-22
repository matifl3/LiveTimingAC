package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;

/** T-23: cola acotada e hilo escritor (RB-03, C5). Sin sleep: el hilo se espera con un latch (C11). */
class ProcesadorPaquetesTest {

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();

	@Test
	void procesaTresEventosEnOrdenSinArrancarElHilo() {
		List<Evento> aplicados = new ArrayList<>();
		ProcesadorPaquetes procesador = new ProcesadorPaquetes(contadores, aplicados::add);

		procesador.procesar(timing(1));
		procesador.procesar(new Tick());
		procesador.procesar(timing(2));

		assertThat(aplicados).containsExactly(timing(1), new Tick(), timing(2));
	}

	@Test
	void laColaTieneDiezMilLugares() {
		ProcesadorPaquetes procesador = new ProcesadorPaquetes(contadores, evento -> {
		});

		for (int k = 0; k < 3; k++) {
			procesador.encolar(new Tick());
		}

		assertThat(procesador.pendientes()).isEqualTo(3);
		assertThat(procesador.lugaresLibres()).isEqualTo(10_000 - 3);
	}

	@Test
	void unSoloHiloEscritorConsumeLaColaEnOrden() throws Exception {
		List<Evento> aplicados = new CopyOnWriteArrayList<>();
		List<String> hilos = new CopyOnWriteArrayList<>();
		CountDownLatch listos = new CountDownLatch(3);
		ProcesadorPaquetes procesador = new ProcesadorPaquetes(contadores, evento -> {
			aplicados.add(evento);
			hilos.add(Thread.currentThread().getName());
			listos.countDown();
		});
		procesador.encolar(timing(1));
		procesador.encolar(timing(2));
		procesador.encolar(timing(3));

		procesador.iniciar();
		try {
			assertThat(listos.await(5, TimeUnit.SECONDS)).isTrue();
		} finally {
			procesador.detener();
		}

		assertThat(aplicados).containsExactly(timing(1), timing(2), timing(3));
		assertThat(hilos).containsOnly("hilo-escritor");
		assertThat(procesador.estaCorriendo()).isFalse();
	}

	@Test
	void unErrorEnUnEventoNoCortaElHilo() throws Exception {
		CountDownLatch segundo = new CountDownLatch(1);
		ProcesadorPaquetes procesador = new ProcesadorPaquetes(contadores, evento -> {
			if (evento instanceof Tick) {
				throw new IllegalStateException("falla de prueba");
			}
			segundo.countDown();
		});
		procesador.iniciar();
		try {
			procesador.encolar(new Tick());
			procesador.encolar(timing(1));

			assertThat(segundo.await(5, TimeUnit.SECONDS)).isTrue();
		} finally {
			procesador.detener();
		}
	}

	// ---------- T-24 ----------

	@Test
	void descartaTimingConLaColaAl80PorCiento() {
		ProcesadorPaquetes procesador = new ProcesadorPaquetes(contadores, evento -> {
		});
		llenar(procesador, 7_999);

		procesador.encolar(timing(1));
		assertThat(procesador.pendientes()).as("con 7999 todavía entra").isEqualTo(8_000);

		procesador.encolar(timing(2));
		assertThat(procesador.pendientes()).as("al 80 % se descarta").isEqualTo(8_000);
		assertThat(contadores.valor(ContadoresDiagnostico.TIMING_COLA)).isEqualTo(1);
		assertThat(contadores.resumen()).contains("timing_cola=1");
	}

	@Test
	void nuncaDescartaSesionNiComandos() throws Exception {
		PaqueteRecibido sesion = sesion();
		CountDownLatch aplicada = new CountDownLatch(1);
		ProcesadorPaquetes procesador = new ProcesadorPaquetes(contadores, evento -> {
			if (evento == sesion) {
				aplicada.countDown();
			}
		});
		llenar(procesador, 8_000);

		procesador.encolar(sesion());
		procesador.encolar(new Tick());
		assertThat(procesador.pendientes()).isEqualTo(8_002);

		// Con la cola llena, quien encola espera a que el hilo escritor libere un lugar.
		llenar(procesador, procesador.lugaresLibres());
		Thread productor = new Thread(() -> procesador.encolar(sesion));
		productor.start();
		procesador.iniciar();
		try {
			assertThat(aplicada.await(5, TimeUnit.SECONDS)).isTrue();
		} finally {
			procesador.detener();
			productor.join(5_000);
		}
		assertThat(contadores.valor(ContadoresDiagnostico.TIMING_COLA)).isZero();
	}

	private static void llenar(ProcesadorPaquetes procesador, int cantidad) {
		for (int k = 0; k < cantidad; k++) {
			procesador.encolar(new Tick());
		}
	}

	private static PaqueteRecibido sesion() {
		return new PaqueteRecibido(new PaqueteSesion("0123456789abcdef0123456789abcdef", "e1e48c61", 7, null, null,
				"monza", "", 2, "", List.of()), InetSocketAddress.createUnresolved("203.0.113.7", 50000));
	}

	private static PaqueteRecibido timing(long seq) {
		return new PaqueteRecibido(new PaqueteTiming("0123456789abcdef0123456789abcdef", "e1e48c61", seq, null, null,
				1000, List.of()), InetSocketAddress.createUnresolved("203.0.113.7", 50000));
	}
}

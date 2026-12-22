package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.PaqueteTiming;

/** T-23: cola acotada e hilo escritor (RB-03, C5). Sin sleep: el hilo se espera con un latch (C11). */
class ProcesadorPaquetesTest {

	@Test
	void procesaTresEventosEnOrdenSinArrancarElHilo() {
		List<Evento> aplicados = new ArrayList<>();
		ProcesadorPaquetes procesador = new ProcesadorPaquetes(aplicados::add);

		procesador.procesar(timing(1));
		procesador.procesar(new Tick());
		procesador.procesar(timing(2));

		assertThat(aplicados).containsExactly(timing(1), new Tick(), timing(2));
	}

	@Test
	void laColaTieneDiezMilLugares() {
		ProcesadorPaquetes procesador = new ProcesadorPaquetes(evento -> {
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
		ProcesadorPaquetes procesador = new ProcesadorPaquetes(evento -> {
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
		ProcesadorPaquetes procesador = new ProcesadorPaquetes(evento -> {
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

	private static PaqueteRecibido timing(long seq) {
		return new PaqueteRecibido(new PaqueteTiming("0123456789abcdef0123456789abcdef", "e1e48c61", seq, null, null,
				1000, List.of()), InetSocketAddress.createUnresolved("203.0.113.7", 50000));
	}
}

package ac.livetiming.salas;

import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.SmartLifecycle;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.publicacion.PublicadorEstado;
import ac.livetiming.recepcion.EmisorAcks;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;

/**
 * Único hilo escritor (RB-03, C5, D1): consume una sola cola de eventos, de a uno y en orden.
 * Con la cola al 80 % se descartan los {@code timing}; el resto nunca se descarta y, si la cola está llena,
 * quien encola espera.
 */
@Component
public class ProcesadorPaquetes implements SmartLifecycle {

	static final int CAPACIDAD = 10_000;
	/** El 80 % de la capacidad. */
	static final int TOPE_TIMING = CAPACIDAD * 8 / 10;

	private static final Logger LOG = LoggerFactory.getLogger(ProcesadorPaquetes.class);

	private final BlockingQueue<Evento> cola = new ArrayBlockingQueue<>(CAPACIDAD);
	private final ContadoresDiagnostico contadores;
	private final Predicate<Evento> aplicar;
	private final Consumer<PaqueteRecibido> pedirAck;
	private volatile Thread hilo;

	@Autowired
	public ProcesadorPaquetes(ContadoresDiagnostico contadores, RegistroSalas registro, PublicadorEstado publicador,
			EmisorAcks acks) {
		this(contadores, evento -> switch (evento) {
			case PaqueteRecibido recibido -> registro.aplicar(recibido);
			case Tick tick -> {
				contadores.resumirSiCorresponde(registro.ahora());
				registro.borrarVencidas();
				// Las vueltas primero: la foto avisa que cambiaron y el pedido tiene que encontrarlas.
				publicador.publicarVueltas(registro.vueltas());
				// Armar las fotos puede guardar un resultado: también tiene que estar antes que la foto que lo anuncia.
				Map<String, EstadoSala> fotos = registro.fotos();
				publicador.publicarAnteriores(registro.anteriores());
				publicador.publicar(fotos);
				yield false;
			}
		}, recibido -> acks.enviar(recibido.paquete().sala(), recibido.paquete().emisor(), recibido.paquete().seq(),
				recibido.origen()));
	}

	/** Cada 250 ms. Solo encola: el trabajo lo hace el hilo escritor (C5). */
	@Scheduled(fixedDelay = 250)
	void programarTick() {
		encolar(new Tick());
	}

	ProcesadorPaquetes(ContadoresDiagnostico contadores, Predicate<Evento> aplicar) {
		this(contadores, aplicar, recibido -> {
		});
	}

	ProcesadorPaquetes(ContadoresDiagnostico contadores, Predicate<Evento> aplicar,
			Consumer<PaqueteRecibido> pedirAck) {
		this.pedirAck = pedirAck;
		this.contadores = contadores;
		this.aplicar = aplicar;
	}

	/** Deja el evento en la cola, salvo un {@code timing} con la cola al 80 %. Lo pueden llamar varios hilos. */
	public void encolar(Evento evento) {
		if (cola.size() >= TOPE_TIMING && evento instanceof PaqueteRecibido recibido
				&& recibido.paquete() instanceof PaqueteTiming) {
			contadores.incrementar(ContadoresDiagnostico.TIMING_COLA);
			return;
		}
		try {
			cola.put(evento);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/**
	 * Aplica un evento y dice si el paquete se aceptó; solo entonces pide el ack (RB-02). Solo lo llama
	 * el hilo escritor (y los tests, sin arrancarlo). Un error no lo corta.
	 */
	boolean procesar(Evento evento) {
		try {
			boolean aceptado = aplicar.test(evento);
			if (aceptado && evento instanceof PaqueteRecibido recibido) {
				contadores.incrementar(ContadoresDiagnostico.ACEPTADOS);
				pedirAck.accept(recibido);
			}
			return aceptado;
		} catch (RuntimeException e) {
			contadores.incrementar(ContadoresDiagnostico.ERRORES_ESCRITOR);
			LOG.warn("Error al procesar un evento: {}", e.toString());
			return false;
		}
	}

	@Override
	public void start() {
		hilo = new Thread(this::consumir, "hilo-escritor");
		hilo.setDaemon(true);
		hilo.start();
	}

	/** Interrumpe el hilo y lo espera. Lo que quede en la cola se pierde, como las salas al apagar. */
	@Override
	public void stop() {
		Thread actual = hilo;
		if (actual == null) {
			return;
		}
		actual.interrupt();
		try {
			actual.join(1_000);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		hilo = null;
	}

	/** Arranca antes que el receptor y se detiene después. */
	@Override
	public int getPhase() {
		return SmartLifecycle.DEFAULT_PHASE - 1;
	}

	@Override
	public boolean isRunning() {
		return hilo != null && hilo.isAlive();
	}

	int pendientes() {
		return cola.size();
	}

	int lugaresLibres() {
		return cola.remainingCapacity();
	}

	private void consumir() {
		try {
			while (!Thread.currentThread().isInterrupted()) {
				procesar(cola.take());
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}

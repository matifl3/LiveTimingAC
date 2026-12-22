package ac.livetiming.salas;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Único hilo escritor (RB-03, C5, D1): consume una sola cola de eventos, de a uno y en orden.
 * Si la cola está llena, quien encola espera. Todavía no está conectado al receptor.
 */
public class ProcesadorPaquetes {

	static final int CAPACIDAD = 10_000;

	private static final Logger LOG = LoggerFactory.getLogger(ProcesadorPaquetes.class);

	private final BlockingQueue<Evento> cola = new ArrayBlockingQueue<>(CAPACIDAD);
	private final Consumer<Evento> aplicar;
	private volatile Thread hilo;

	ProcesadorPaquetes(Consumer<Evento> aplicar) {
		this.aplicar = aplicar;
	}

	/** Deja el evento en la cola. Lo pueden llamar varios hilos. */
	public void encolar(Evento evento) {
		try {
			cola.put(evento);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** Aplica un evento. Solo lo llama el hilo escritor (y los tests, sin arrancarlo). Un error no lo corta. */
	void procesar(Evento evento) {
		try {
			aplicar.accept(evento);
		} catch (RuntimeException e) {
			LOG.warn("Error al procesar un evento: {}", e.toString());
		}
	}

	public void iniciar() {
		hilo = new Thread(this::consumir, "hilo-escritor");
		hilo.setDaemon(true);
		hilo.start();
	}

	/** Interrumpe el hilo y lo espera. Lo que quede en la cola se pierde, como las salas al apagar. */
	public void detener() {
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

	boolean estaCorriendo() {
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

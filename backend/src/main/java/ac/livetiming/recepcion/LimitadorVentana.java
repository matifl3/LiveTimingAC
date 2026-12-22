package ac.livetiming.recepcion;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite de pedidos por clave (IP, o sala y emisor) con una ventana fija de 1 s (D7, RB-01).
 * La ventana empieza al principio de cada segundo del {@link Clock}: en el borde entre dos ventanas
 * pueden pasar hasta el doble del tope, y eso se acepta. Sin locks: un mapa concurrente del JDK (C5).
 */
public class LimitadorVentana {

	static final long VENTANA_MS = 1_000;

	/** Cuántos pedidos llegaron en la ventana que empieza en {@code inicio} (ms de época). */
	private record Ventana(long inicio, int cuenta) {
	}

	private final Clock reloj;
	private final int tope;
	private final ConcurrentHashMap<String, Ventana> ventanas = new ConcurrentHashMap<>();

	public LimitadorVentana(Clock reloj, int tope) {
		this.reloj = reloj;
		this.tope = tope;
	}

	/** Registra un pedido de la clave y dice si entra dentro del tope de su ventana. */
	public boolean permitir(String clave) {
		long ahora = reloj.millis();
		long inicio = ahora - Math.floorMod(ahora, VENTANA_MS);
		Ventana ventana = ventanas.merge(clave, new Ventana(inicio, 1), (vieja, nueva) -> vieja.inicio() == inicio
				// Pasado el tope no se sigue contando, para que la cuenta no desborde.
				? new Ventana(inicio, Math.min(vieja.cuenta() + 1, tope + 1))
				: nueva);
		return ventana.cuenta() <= tope;
	}

	boolean tieneClave(String clave) {
		return ventanas.containsKey(clave);
	}
}

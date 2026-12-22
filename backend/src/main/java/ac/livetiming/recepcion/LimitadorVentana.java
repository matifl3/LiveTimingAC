package ac.livetiming.recepcion;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Límite de pedidos por clave (IP, o sala y emisor) con una ventana fija de 1 s (D7, RB-01).
 * La ventana empieza al principio de cada segundo del {@link Clock}: en el borde entre dos ventanas
 * pueden pasar hasta el doble del tope, y eso se acepta. Sin locks: un mapa concurrente del JDK (C5).
 * El propio limitador borra las claves vencidas cuando pasó 1 minuto desde la última limpieza,
 * así el mapa no crece sin tope con IPs que dejaron de mandar.
 */
public class LimitadorVentana {

	static final long VENTANA_MS = 1_000;
	static final long LIMPIEZA_MS = 60_000;

	/** Cuántos pedidos llegaron en la ventana que empieza en {@code inicio} (ms de época). */
	private record Ventana(long inicio, int cuenta) {
	}

	private final Clock reloj;
	private final int tope;
	private final ConcurrentHashMap<String, Ventana> ventanas = new ConcurrentHashMap<>();
	private final AtomicLong ultimaLimpieza;

	public LimitadorVentana(Clock reloj, int tope) {
		this.reloj = reloj;
		this.tope = tope;
		this.ultimaLimpieza = new AtomicLong(reloj.millis());
	}

	/** Registra un pedido de la clave y dice si entra dentro del tope de su ventana. */
	public boolean permitir(String clave) {
		long ahora = reloj.millis();
		long inicio = ahora - Math.floorMod(ahora, VENTANA_MS);
		limpiarSiCorresponde(ahora, inicio);
		Ventana ventana = ventanas.merge(clave, new Ventana(inicio, 1), (vieja, nueva) -> vieja.inicio() == inicio
				// Pasado el tope no se sigue contando, para que la cuenta no desborde.
				? new Ventana(inicio, Math.min(vieja.cuenta() + 1, tope + 1))
				: nueva);
		return ventana.cuenta() <= tope;
	}

	/** Si pasó 1 minuto desde la última limpieza, borra las ventanas anteriores a la actual. */
	private void limpiarSiCorresponde(long ahora, long inicioActual) {
		long ultima = ultimaLimpieza.get();
		if (ahora - ultima >= LIMPIEZA_MS && ultimaLimpieza.compareAndSet(ultima, ahora)) {
			ventanas.values().removeIf(ventana -> ventana.inicio() < inicioActual);
		}
	}

	boolean tieneClave(String clave) {
		return ventanas.containsKey(clave);
	}
}

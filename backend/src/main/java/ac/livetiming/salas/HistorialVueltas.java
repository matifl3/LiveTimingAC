package ac.livetiming.salas;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Las vueltas de un auto (RB-13). Solo lo toca el hilo escritor (C5). */
class HistorialVueltas {

	/** Cuánto se esperan entre sí las dos señales de una vuelta. */
	private static final Duration ESPERA = Duration.ofSeconds(2);

	private final List<Vuelta> vueltas = new ArrayList<>();
	/** Último {@code vueltas} contado; null hasta la línea base. */
	private Integer vueltasContadas;
	/** Última {@code ultima} mayor que 0; null si todavía no hubo. */
	private Integer ultimaContada;
	/** Vuelta que subió y espera su {@code ultima}; null si no hay. */
	private Vuelta pendiente;
	private Instant pendienteDesde;
	/** Cambio de {@code ultima} que todavía no se usó, y cuándo llegó; null si no hay. */
	private Integer ultimaNueva;
	private Instant ultimaNuevaEn;

	/** Procesa un timing del auto. Un null es sin dato y un {@code ultima} 0, sin tiempo. */
	void aplicar(Integer numero, Integer ultima, long ts, Instant ahora) {
		boolean cambio = ultima != null && ultima > 0 && !ultima.equals(ultimaContada);
		if (cambio) {
			ultimaContada = ultima;
		}
		// Hasta la línea base solo se toman las referencias.
		if (vueltasContadas == null) {
			vueltasContadas = numero;
			return;
		}
		if (cambio) {
			ultimaNueva = ultima;
			ultimaNuevaEn = ahora;
		}
		if (numero != null && numero > vueltasContadas) {
			// Un cambio anterior a la subida sirve solo si es reciente.
			if (ultimaNueva != null && Duration.between(ultimaNuevaEn, ahora).compareTo(ESPERA) > 0) {
				ultimaNueva = null;
			}
			// La que seguía pendiente ya no puede tener tiempo.
			if (pendiente != null) {
				vueltas.add(pendiente);
			}
			// Las intermedias de un salto se registran sin tiempo.
			for (int intermedia = vueltasContadas + 1; intermedia < numero; intermedia++) {
				vueltas.add(new Vuelta(intermedia, null, ts));
			}
			vueltasContadas = numero;
			pendiente = new Vuelta(numero, null, ts);
			pendienteDesde = ahora;
		}
		if (pendiente != null && ultimaNueva != null) {
			vueltas.add(new Vuelta(pendiente.numero(), ultimaNueva, pendiente.ts()));
			pendiente = null;
			ultimaNueva = null;
		} else if (pendiente != null && Duration.between(pendienteDesde, ahora).compareTo(ESPERA) >= 0) {
			// Sin ultima nueva no se repite la anterior: la vuelta queda sin tiempo (C7).
			vueltas.add(pendiente);
			pendiente = null;
		}
	}

	/** Deja todo como en un auto nuevo. */
	void reiniciar() {
		vueltas.clear();
		vueltasContadas = null;
		ultimaContada = null;
		pendiente = null;
		ultimaNueva = null;
	}

	List<Vuelta> vueltas() {
		return vueltas;
	}

	Integer vueltasContadas() {
		return vueltasContadas;
	}

	Integer ultimaContada() {
		return ultimaContada;
	}
}

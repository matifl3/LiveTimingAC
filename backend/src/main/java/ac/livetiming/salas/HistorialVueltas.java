package ac.livetiming.salas;

import java.util.ArrayList;
import java.util.List;

/** Las vueltas de un auto (RB-13). Solo lo toca el hilo escritor (C5). */
class HistorialVueltas {

	private final List<Vuelta> vueltas = new ArrayList<>();
	/** Último {@code vueltas} contado; null hasta la línea base. */
	private Integer vueltasContadas;
	/** Última {@code ultima} mayor que 0; null si todavía no hubo. */
	private Integer ultimaContada;

	/** Procesa un timing del auto. Un null es sin dato y un {@code ultima} 0, sin tiempo. */
	void aplicar(Integer numero, Integer ultima) {
		if (ultima != null && ultima > 0) {
			ultimaContada = ultima;
		}
		if (vueltasContadas == null) {
			vueltasContadas = numero;
		}
	}

	/** Deja todo como en un auto nuevo. */
	void reiniciar() {
		vueltas.clear();
		vueltasContadas = null;
		ultimaContada = null;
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

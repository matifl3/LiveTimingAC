package ac.livetiming.salas;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import ac.livetiming.publicacion.VueltasSala;

/** Las vueltas de un auto (RB-13). Solo lo toca el hilo escritor (C5). */
class HistorialVueltas {

	static final int MAXIMO = 200;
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
	/** {@code ts} del timing con una baja de {@code vueltas} sin confirmar; null si no hay. */
	private Long tsDeLaBaja;
	/** Si el auto se informó en boxes durante la vuelta que está recorriendo. */
	private boolean enBoxes;
	/** Sube con cada cambio de la lista, para saber cuándo hay que volver a leerla. */
	private int version;
	/** El ritmo de la lista actual; null hasta que alguien lo pida después de un cambio. */
	private Ritmo ritmo;
	/** La copia de la lista que se publica; null igual que el ritmo. */
	private List<VueltasSala.Vuelta> copia;

	/**
	 * Procesa un timing del auto. Un null es sin dato y un {@code ultima} 0, sin tiempo. Devuelve true si
	 * una baja confirmada reinició el historial, para que el auto borre sus cruces.
	 */
	boolean aplicar(Integer numero, Integer ultima, Boolean boxes, long ts, Instant ahora) {
		boolean reiniciado = false;
		if (numero != null && vueltasContadas != null) {
			if (numero >= vueltasContadas) {
				tsDeLaBaja = null;
			} else if (tsDeLaBaja != null && tsDeLaBaja != ts) {
				// Dos seguidos menores: se empieza de nuevo y este timing es la línea base.
				reiniciar();
				reiniciado = true;
			} else {
				// Puede ser un dato suelto: se ignora entero hasta ver el siguiente. El mismo ts es un datagrama
				// repetido y no confirma.
				tsDeLaBaja = ts;
				return false;
			}
		}
		// El timing en el que sube vueltas ya es de la vuelta siguiente.
		boolean subio = numero != null && vueltasContadas != null && numero > vueltasContadas;
		boolean boxesDeLaQueCierra = enBoxes;
		enBoxes = Boolean.TRUE.equals(boxes) || !subio && enBoxes;
		boolean cambio = ultima != null && ultima > 0 && !ultima.equals(ultimaContada);
		if (cambio) {
			ultimaContada = ultima;
		}
		// Hasta la línea base solo se toman las referencias.
		if (vueltasContadas == null) {
			vueltasContadas = numero;
			return reiniciado;
		}
		if (cambio) {
			ultimaNueva = ultima;
			ultimaNuevaEn = ahora;
		}
		if (subio) {
			// Un cambio anterior a la subida sirve solo si es reciente.
			if (ultimaNueva != null && Duration.between(ultimaNuevaEn, ahora).compareTo(ESPERA) > 0) {
				ultimaNueva = null;
			}
			// La que seguía pendiente ya no puede tener tiempo.
			if (pendiente != null) {
				agregar(pendiente);
			}
			// Las intermedias de un salto van sin tiempo. Solo las que entran en el tope, para que un salto
			// enorme no trabe al hilo escritor.
			for (int intermedia = Math.max(vueltasContadas + 1, numero - MAXIMO + 1); intermedia < numero; intermedia++) {
				agregar(new Vuelta(intermedia, null, ts, false));
			}
			vueltasContadas = numero;
			pendiente = new Vuelta(numero, null, ts, boxesDeLaQueCierra);
			pendienteDesde = ahora;
		}
		if (pendiente != null && ultimaNueva != null) {
			agregar(new Vuelta(pendiente.numero(), ultimaNueva, pendiente.ts(), pendiente.boxes()));
			pendiente = null;
			ultimaNueva = null;
		} else if (pendiente != null && Duration.between(pendienteDesde, ahora).compareTo(ESPERA) >= 0) {
			// Sin ultima nueva no se repite la anterior: la vuelta queda sin tiempo (C7).
			agregar(pendiente);
			pendiente = null;
		}
		return reiniciado;
	}

	/** Al pasar el tope se borra la más vieja. */
	private void agregar(Vuelta vuelta) {
		vueltas.add(vuelta);
		cambio();
		if (vueltas.size() > MAXIMO) {
			vueltas.remove(0);
		}
	}

	/** Deja todo como en un auto nuevo. */
	void reiniciar() {
		vueltas.clear();
		vueltasContadas = null;
		ultimaContada = null;
		pendiente = null;
		ultimaNueva = null;
		tsDeLaBaja = null;
		enBoxes = false;
		cambio();
	}

	private void cambio() {
		version++;
		ritmo = null;
		copia = null;
	}

	Ritmo ritmo() {
		if (ritmo == null) {
			ritmo = Ritmo.calcular(vueltas);
		}
		return ritmo;
	}

	int version() {
		return version;
	}

	/** La lista inmutable para REST: se rehace solo si cambió. */
	List<VueltasSala.Vuelta> copia() {
		if (copia == null) {
			List<Boolean> cuenta = ritmo().cuenta();
			copia = IntStream.range(0, vueltas.size())
					.mapToObj(n -> new VueltasSala.Vuelta(vueltas.get(n).numero(), vueltas.get(n).tiempo(),
							vueltas.get(n).boxes(), cuenta.get(n)))
					// Sin nulos posibles: así el record no la vuelve a copiar.
					.collect(Collectors.toUnmodifiableList());
		}
		return copia;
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

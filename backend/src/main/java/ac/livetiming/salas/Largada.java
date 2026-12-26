package ac.livetiming.salas;

import java.util.Collection;
import java.util.List;

import ac.livetiming.recepcion.AutoTiming;

/** Qué vio la sala de la largada (rama 14, RF-3). */
enum Largada {
	DESCONOCIDA, EN_GRILLA, VISTA, NO_VISTA;

	/** En km/h: en la grilla nadie llega a {@code DETENIDO}, y larga el primero que pasa {@code EN_CARRERA}. */
	private static final double DETENIDO = 5;
	private static final double EN_CARRERA = 30;

	/** El estado siguiente según los autos conectados con piloto. No cambia nada. */
	static Largada paso(Largada estado, Collection<Auto> autos) {
		// También al volver a largar la misma sesión.
		if (todosEnGrilla(autos)) {
			return EN_GRILLA;
		}
		List<AutoTiming> datos = datos(autos);
		boolean alguienCorre = datos.stream().anyMatch(t -> t.vel() != null && t.vel() > EN_CARRERA);
		if (estado == EN_GRILLA && alguienCorre) {
			return VISTA;
		}
		boolean conVueltas = datos.stream().anyMatch(t -> t.vueltas() != null && t.vueltas() > 0);
		return estado == DESCONOCIDA && (alguienCorre || conVueltas) ? NO_VISTA : estado;
	}

	static boolean todosEnGrilla(Collection<Auto> autos) {
		long presentes = autos.stream().filter(Largada::presente).count();
		List<AutoTiming> datos = datos(autos);
		return !datos.isEmpty() && datos.size() == presentes && datos.stream().allMatch(Largada::enGrilla);
	}

	/**
	 * Si se volvió a largar la misma sesión: a todos los conectados que ya habían corrido les bajaron las vueltas.
	 * Vale también para la vuelta a la grilla. Quien nunca largó no cuenta: si solo queda él, no se vuelve a largar.
	 * Tampoco alcanza con bajas sueltas: quien se reconectó y queda solo no vuelve a largar.
	 */
	static boolean esNuevaLargada(Collection<Auto> autos) {
		return !algunoSigueCorriendo(autos)
				&& autos.stream().filter(Largada::presente).anyMatch(a -> a.bajaronSusVueltas() && !a.bajaSuelta());
	}

	/** Si algún conectado conserva las vueltas que hizo: las bajas que haya son sueltas. */
	static boolean algunoSigueCorriendo(Collection<Auto> autos) {
		return autos.stream().filter(Largada::presente).anyMatch(a -> a.corrio() && !a.bajaronSusVueltas());
	}

	/** Si todos los conectados con piloto ya informaron su posición. */
	static boolean todosConPosicion(Collection<Auto> autos) {
		return autos.stream().filter(Largada::presente).map(Auto::ultimoTiming)
				.allMatch(t -> t != null && t.posVivo() != null && t.posVivo() > 0);
	}

	private static List<AutoTiming> datos(Collection<Auto> autos) {
		return autos.stream().filter(Largada::presente).map(Auto::ultimoTiming).filter(t -> t != null).toList();
	}

	private static boolean presente(Auto auto) {
		boolean desconectado = auto.ultimoTiming() != null && Boolean.FALSE.equals(auto.ultimoTiming().conectado());
		return auto.piloto() != null && !auto.piloto().isEmpty() && !desconectado;
	}

	private static boolean enGrilla(AutoTiming datos) {
		return datos.vueltas() != null && datos.vueltas() == 0 && datos.vel() != null && datos.vel() < DETENIDO;
	}
}

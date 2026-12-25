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
		List<Auto> presentes = autos.stream().filter(Largada::presente).toList();
		List<AutoTiming> datos = presentes.stream().map(Auto::ultimoTiming).filter(t -> t != null).toList();
		// También al volver a largar la misma sesión.
		if (!datos.isEmpty() && datos.size() == presentes.size() && datos.stream().allMatch(Largada::enGrilla)) {
			return EN_GRILLA;
		}
		boolean alguienCorre = datos.stream().anyMatch(t -> t.vel() != null && t.vel() > EN_CARRERA);
		if (estado == EN_GRILLA && alguienCorre) {
			return VISTA;
		}
		boolean conVueltas = datos.stream().anyMatch(t -> t.vueltas() != null && t.vueltas() > 0);
		return estado == DESCONOCIDA && (alguienCorre || conVueltas) ? NO_VISTA : estado;
	}

	private static boolean presente(Auto auto) {
		boolean desconectado = auto.ultimoTiming() != null && Boolean.FALSE.equals(auto.ultimoTiming().conectado());
		return auto.piloto() != null && !auto.piloto().isEmpty() && !desconectado;
	}

	private static boolean enGrilla(AutoTiming datos) {
		return datos.vueltas() != null && datos.vueltas() == 0 && datos.vel() != null && datos.vel() < DETENIDO;
	}
}

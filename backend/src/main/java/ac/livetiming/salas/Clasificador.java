package ac.livetiming.salas;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/** Ordena y numera los autos de una sala (RB-12). No cambia nada. La llama solo el hilo escritor (C5). */
final class Clasificador {

	private static final int PRACTICA = 0;
	private static final int QUALY = 1;

	private Clasificador() {
	}

	static List<Fila> clasificar(Sala sala) {
		boolean porMejorVuelta = sala.tipoConfirmado() == PRACTICA || sala.tipoConfirmado() == QUALY;
		Function<Auto, Integer> dato = porMejorVuelta ? Clasificador::mejor : Clasificador::posVivo;
		List<Auto> ordenados = sala.autos().stream()
				.filter(Clasificador::visible)
				// Los desconectados al final; cada grupo con el mismo criterio.
				.sorted(Comparator.comparing(Clasificador::desconectado)
						.thenComparing(dato, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
						// Sin el dato no hay hora que comparar: esos van solo por i.
						.thenComparing(a -> porMejorVuelta && mejor(a) != null ? a.horaDelMejor() : null,
								Comparator.nullsLast(Comparator.<Instant>naturalOrder()))
						.thenComparingInt(Auto::i))
				.toList();
		List<Fila> filas = new ArrayList<>();
		for (Auto auto : ordenados) {
			String nombre = tieneNombre(auto) ? auto.piloto() : auto.ultimoNombre();
			filas.add(new Fila(auto, filas.size() + 1, nombre, estado(auto)));
		}
		return List.copyOf(filas);
	}

	/** Sin piloto se oculta, salvo un desconectado que alguna vez tuvo nombre. */
	private static boolean visible(Auto auto) {
		return tieneNombre(auto) || desconectado(auto) && auto.ultimoNombre() != null;
	}

	private static boolean tieneNombre(Auto auto) {
		return auto.piloto() != null && !auto.piloto().isEmpty();
	}

	/** Solo {@code conectado=false}: null cuenta como conectado. */
	private static boolean desconectado(Auto auto) {
		return auto.ultimoTiming() != null && Boolean.FALSE.equals(auto.ultimoTiming().conectado());
	}

	private static EstadoAuto estado(Auto auto) {
		if (desconectado(auto)) {
			return EstadoAuto.DESCONECTADO;
		}
		boolean enBoxes = auto.ultimoTiming() != null && Boolean.TRUE.equals(auto.ultimoTiming().boxes());
		return enBoxes ? EstadoAuto.BOXES : EstadoAuto.EN_PISTA;
	}

	/** Null si no hay dato: sin timing, null o 0. */
	private static Integer posVivo(Auto auto) {
		return auto.ultimoTiming() == null ? null : positivo(auto.ultimoTiming().posVivo());
	}

	private static Integer mejor(Auto auto) {
		return auto.ultimoTiming() == null ? null : positivo(auto.ultimoTiming().mejor());
	}

	private static Integer positivo(Integer valor) {
		return valor == null || valor <= 0 ? null : valor;
	}
}

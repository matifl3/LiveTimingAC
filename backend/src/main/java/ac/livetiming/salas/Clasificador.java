package ac.livetiming.salas;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Ordena y numera los autos de una sala (RB-12). No cambia nada. La llama solo el hilo escritor (C5). */
final class Clasificador {

	private Clasificador() {
	}

	static List<Fila> clasificar(Sala sala) {
		List<Auto> ordenados = sala.autos().stream()
				.sorted(Comparator.<Auto, Integer>comparing(Clasificador::posVivo,
						Comparator.nullsLast(Comparator.naturalOrder())).thenComparingInt(Auto::i))
				.toList();
		List<Fila> filas = new ArrayList<>();
		for (Auto auto : ordenados) {
			filas.add(new Fila(auto, filas.size() + 1, auto.piloto()));
		}
		return List.copyOf(filas);
	}

	/** Null si no hay dato: sin timing, null o 0. */
	private static Integer posVivo(Auto auto) {
		return auto.ultimoTiming() == null ? null : positivo(auto.ultimoTiming().posVivo());
	}

	private static Integer positivo(Integer valor) {
		return valor == null || valor <= 0 ? null : valor;
	}
}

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
				.sorted(Comparator.comparing(dato, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
						// Sin el dato no hay hora que comparar: esos van solo por i.
						.thenComparing(a -> porMejorVuelta && mejor(a) != null ? a.horaDelMejor() : null,
								Comparator.nullsLast(Comparator.<Instant>naturalOrder()))
						.thenComparingInt(Auto::i))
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

	private static Integer mejor(Auto auto) {
		return auto.ultimoTiming() == null ? null : positivo(auto.ultimoTiming().mejor());
	}

	private static Integer positivo(Integer valor) {
		return valor == null || valor <= 0 ? null : valor;
	}
}

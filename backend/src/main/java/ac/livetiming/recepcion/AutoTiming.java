package ac.livetiming.recepcion;

/**
 * Un auto de un paquete {@code timing}. Solo {@code i} es obligatorio; null es «sin dato»,
 * que no es lo mismo que 0. Los tiempos van en ms y 0 significa «sin tiempo».
 */
public record AutoTiming(
		int i,
		Integer pos,
		Integer posVivo,
		Integer vueltas,
		Double spline,
		Double x,
		Double z,
		Double vel,
		Integer actual,
		Integer ultima,
		Integer mejor,
		Boolean boxes,
		Boolean conectado) {
}

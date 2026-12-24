package ac.livetiming.salas;

import java.util.List;

/**
 * El ritmo de un auto, a partir de su historial. {@code cuenta} dice, vuelta por vuelta, cuáles entran; los
 * tiempos van en ms y null es sin dato.
 */
record Ritmo(Integer mediana, List<Boolean> cuenta, Integer promedio) {

	private static final int ULTIMAS = 5;

	/**
	 * Cuentan las vueltas con tiempo, sin boxes y que no pasen del 107 % de la mediana de las que tienen tiempo y
	 * no son con boxes. El promedio es el de las últimas 5 que cuentan.
	 */
	static Ritmo calcular(List<Vuelta> vueltas) {
		int[] base = vueltas.stream().filter(Ritmo::sirve).mapToInt(Vuelta::tiempo).sorted().toArray();
		if (base.length == 0) {
			return new Ritmo(null, vueltas.stream().map(v -> false).toList(), null);
		}
		// El doble de la mediana es entero aun con una cantidad par, así el límite se compara sin decimales.
		long dobleMediana = (long) base[(base.length - 1) / 2] + base[base.length / 2];
		List<Boolean> cuenta = vueltas.stream()
				.map(v -> sirve(v) && v.tiempo() * 200L <= dobleMediana * 107)
				.toList();
		long suma = 0;
		int sumadas = 0;
		for (int i = vueltas.size() - 1; i >= 0 && sumadas < ULTIMAS; i--) {
			if (cuenta.get(i)) {
				suma += vueltas.get(i).tiempo();
				sumadas++;
			}
		}
		// Siempre hay al menos una que cuenta: la menor de la base nunca pasa de la mediana.
		return new Ritmo((int) ((dobleMediana + 1) / 2), cuenta, (int) Math.round((double) suma / sumadas));
	}

	private static boolean sirve(Vuelta vuelta) {
		return vuelta.tiempo() != null && !vuelta.boxes();
	}
}

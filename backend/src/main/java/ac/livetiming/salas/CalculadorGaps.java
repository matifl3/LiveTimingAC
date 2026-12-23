package ac.livetiming.salas;

/** Cruces de mini-sectores (RB-14). Solo lo usa el hilo escritor (C5). */
final class CalculadorGaps {

	/** El spline llega con 4 decimales; en enteros, un borde exacto no se pierde por redondeo. */
	private static final long UNA_VUELTA = 10_000;
	private static final long UN_SECTOR = UNA_VUELTA / Auto.MINI_SECTORES;

	/** Un avance mayor es un teletransporte o un hueco largo: no se interpola. */
	private static final long AVANCE_MAXIMO = UNA_VUELTA / 10;

	private CalculadorGaps() {
	}

	/** Guarda cada borde que el auto avanzó desde la muestra anterior, interpolado con el {@code ts}. */
	static void registrarCruces(Auto auto, Integer vueltas, Double spline, long ts) {
		if (vueltas == null || spline == null) {
			return;
		}
		Muestra antes = auto.muestra();
		Muestra ahora = new Muestra(vueltas * UNA_VUELTA + Math.round(spline * UNA_VUELTA), ts);
		auto.muestra(ahora);
		if (antes == null || ahora.distancia() - antes.distancia() > AVANCE_MAXIMO) {
			return;
		}
		for (long borde = antes.distancia() / UN_SECTOR + 1; borde <= ahora.distancia() / UN_SECTOR; borde++) {
			double avance = (double) (borde * UN_SECTOR - antes.distancia()) / (ahora.distancia() - antes.distancia());
			long instante = antes.ts() + Math.round((ahora.ts() - antes.ts()) * avance);
			// Repasar lo ya recorrido, tras un retroceso, no registra nada.
			if (auto.ultimoBorde() != null && borde <= auto.ultimoBorde()) {
				continue;
			}
			auto.ultimoBorde(borde);
			int k = (int) (borde % Auto.MINI_SECTORES);
			auto.crucesAnteriores()[k] = auto.cruces()[k];
			auto.cruces()[k] = new Cruce((int) (borde / Auto.MINI_SECTORES), instante);
		}
	}
}

package ac.livetiming.salas;

import java.util.ArrayList;
import java.util.List;

/** Cruces de mini-sectores, gap e intervalo (RB-14). Solo lo usa el hilo escritor (C5). */
final class CalculadorGaps {

	/** El spline llega con 4 decimales; en enteros, un borde exacto no se pierde por redondeo. */
	private static final long UNA_VUELTA = 10_000;
	private static final long UN_SECTOR = UNA_VUELTA / Auto.MINI_SECTORES;

	/** Un avance mayor es un teletransporte o un hueco largo: no se interpola. */
	private static final long AVANCE_MAXIMO = UNA_VUELTA / 10;

	private static final int CARRERA = 2;

	private CalculadorGaps() {
	}

	/**
	 * Gap e intervalo de cada fila, en el mismo orden. El líder es la primera fila del clasificador y «el de
	 * adelante», la anterior.
	 */
	static List<Gap> calcular(List<Fila> filas, int tipo) {
		List<Gap> gaps = new ArrayList<>();
		for (int n = 0; n < filas.size(); n++) {
			Fila fila = filas.get(n);
			if (tipo != CARRERA || n == 0 || fila.estado() == EstadoAuto.DESCONECTADO) {
				gaps.add(new Gap(null, null));
			} else {
				gaps.add(new Gap(diferencia(fila.auto(), filas.get(0).auto()),
						diferencia(fila.auto(), filas.get(n - 1).auto())));
			}
		}
		return List.copyOf(gaps);
	}

	/**
	 * Cuánto después que la referencia pasó el auto por el último borde que cruzó, en la misma vuelta. Null si
	 * falta alguno de los dos cruces o si da negativo.
	 */
	private static Integer diferencia(Auto auto, Auto referencia) {
		Long borde = auto.ultimoBorde();
		if (borde == null) {
			return null;
		}
		int k = (int) (borde % Auto.MINI_SECTORES);
		Cruce propio = auto.cruces()[k];
		Cruce suyo = referencia.cruces()[k];
		if (suyo != null && suyo.vuelta() != propio.vuelta()) {
			suyo = referencia.crucesAnteriores()[k];
		}
		if (suyo == null || suyo.vuelta() != propio.vuelta()) {
			return null;
		}
		long ms = propio.instante() - suyo.instante();
		return ms < 0 || ms > Integer.MAX_VALUE ? null : (int) ms;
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

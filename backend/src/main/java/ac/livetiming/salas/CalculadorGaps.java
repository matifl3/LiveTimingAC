package ac.livetiming.salas;

import java.util.ArrayList;
import java.util.List;

/** Cruces de mini-sectores, gap, intervalo y doblados (RB-14). Solo lo usa el hilo escritor (C5). */
final class CalculadorGaps {

	/** El spline llega con 4 decimales; en enteros, un borde exacto no se pierde por redondeo. */
	private static final long UNA_VUELTA = 10_000;
	private static final long UN_SECTOR = UNA_VUELTA / Auto.MINI_SECTORES;

	/** Un avance mayor es un teletransporte o un hueco largo: no se interpola. */
	private static final long AVANCE_MAXIMO = UNA_VUELTA / 10;

	private static final int PRACTICA = 0;
	private static final int QUALY = 1;
	private static final int CARRERA = 2;
	private static final Gap SIN_DATO = new Gap(null, null, null);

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
			if (n == 0 || fila.estado() == EstadoAuto.DESCONECTADO) {
				gaps.add(SIN_DATO);
				continue;
			}
			Auto lider = filas.get(0).auto();
			Auto anterior = filas.get(n - 1).auto();
			gaps.add(switch (tipo) {
				case PRACTICA, QUALY -> porMejorVuelta(fila.auto(), lider, anterior);
				case CARRERA -> enCarrera(fila.auto(), lider, anterior);
				// Sin tipo confirmado no hay gaps.
				default -> SIN_DATO;
			});
		}
		return List.copyOf(gaps);
	}

	private static Gap porMejorVuelta(Auto auto, Auto lider, Auto anterior) {
		return new Gap(diferenciaDeMejor(auto, lider), diferenciaDeMejor(auto, anterior), null);
	}

	/** Null si falta alguno de los dos {@code mejor} o si da negativo. */
	private static Integer diferenciaDeMejor(Auto auto, Auto referencia) {
		Integer propio = mejor(auto);
		Integer suyo = mejor(referencia);
		return propio == null || suyo == null || propio < suyo ? null : propio - suyo;
	}

	private static Integer mejor(Auto auto) {
		if (auto.ultimoTiming() == null) {
			return null;
		}
		Integer mejor = auto.ultimoTiming().mejor();
		return mejor == null || mejor <= 0 ? null : mejor;
	}

	private static Gap enCarrera(Auto auto, Auto lider, Auto anterior) {
		Integer gapLider = null;
		Integer vueltasDoblado = null;
		if (completaronUnaVuelta(auto, lider)) {
			long alLider = distanciaDeVentaja(lider, auto);
			if (alLider >= UNA_VUELTA) {
				vueltasDoblado = (int) (alLider / UNA_VUELTA);
			} else {
				gapLider = diferencia(auto, lider);
			}
		}
		Integer intervalo = completaronUnaVuelta(auto, anterior)
				&& Math.abs(distanciaDeVentaja(anterior, auto)) < UNA_VUELTA ? diferencia(auto, anterior) : null;
		return new Gap(gapLider, intervalo, vueltasDoblado);
	}

	/** Antes, la grilla detrás de la línea parece ir casi una vuelta adelante. */
	private static boolean completaronUnaVuelta(Auto auto, Auto referencia) {
		return completoUnaVuelta(auto) && completoUnaVuelta(referencia);
	}

	private static boolean completoUnaVuelta(Auto auto) {
		Integer vueltas = auto.historial().vueltasContadas();
		return vueltas != null && vueltas >= 1;
	}

	/** Cuánto más avanzado está uno que otro, en diezmilésimas de vuelta; 0 si no se sabe. */
	private static long distanciaDeVentaja(Auto adelante, Auto atras) {
		if (adelante.muestra() == null || atras.muestra() == null) {
			return 0;
		}
		return adelante.muestra().distancia() - atras.muestra().distancia();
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
		// Un spline que llega redondeado a 1.0 todavía no cruzó la línea.
		long enLaVuelta = Math.min(Math.round(spline * UNA_VUELTA), UNA_VUELTA - 1);
		Muestra ahora = new Muestra(vueltas * UNA_VUELTA + enLaVuelta, ts);
		long avanzado = antes == null ? 0 : ahora.distancia() - antes.distancia();
		// Un salto de casi una vuelta, en cualquier sentido, no es real: es un retroceso sobre la línea, donde
		// vueltas no baja, o vueltas y spline que no cambiaron juntos. La muestra no se adopta.
		if (Math.abs(Math.abs(avanzado) - UNA_VUELTA) <= AVANCE_MAXIMO) {
			return;
		}
		auto.muestra(ahora);
		if (antes == null || avanzado > AVANCE_MAXIMO) {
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

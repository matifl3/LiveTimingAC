package ac.livetiming.salas;

import ac.livetiming.recepcion.AutoTiming;

/** Datos de carrera de un auto (rama 14). Solo lo toca el hilo escritor (C5). */
class DatosCarrera {

	/** Sin datos del auto durante una parada por este tiempo, su duración ya no se sabe. */
	private static final long HUECO_DE_PARADA_MS = 3000;

	private int paradas;
	/** Si hay una parada abierta. */
	private boolean enParada;
	/** {@code ts} del comienzo; null si la parada abierta ya no se puede medir. */
	private Long inicioParada;
	/** Duración en ms de la última parada, corriendo si sigue abierta; null sin dato. */
	private Long duracionParada;
	/** {@code vueltas} al volver a la pista; null sin dato. */
	private Integer vueltasAlSalir;
	/** Últimos valores con dato, para ver el paso de pista a boxes. */
	private Boolean enBoxes;
	private boolean conectado;
	private Integer vueltas;
	private Long ultimoTs;

	/** Procesa un timing del auto. El tiempo es el {@code ts} de la app (C11). */
	void aplicar(AutoTiming datos, long ts, boolean largada) {
		boolean sigueConectado = !Boolean.FALSE.equals(datos.conectado());
		Boolean boxes = datos.boxes();
		if (datos.vueltas() != null) {
			vueltas = datos.vueltas();
		}
		if (!sigueConectado) {
			if (enParada) {
				enParada = false;
				duracionParada = null;
			}
		} else {
			if (enParada && ts - ultimoTs >= HUECO_DE_PARADA_MS) {
				inicioParada = null;
				duracionParada = null;
			}
			if (largada && conectado && Boolean.FALSE.equals(enBoxes) && Boolean.TRUE.equals(boxes)) {
				paradas++;
				enParada = true;
				inicioParada = ts;
				duracionParada = null;
				vueltasAlSalir = null;
			}
			if (enParada && inicioParada != null) {
				duracionParada = ts - inicioParada;
			}
			if (enParada && Boolean.FALSE.equals(boxes)) {
				enParada = false;
				vueltasAlSalir = datos.vueltas();
			}
		}
		if (boxes != null) {
			enBoxes = boxes;
		}
		conectado = sigueConectado;
		ultimoTs = ts;
	}

	int paradas() {
		return paradas;
	}

	Long duracionParada() {
		return duracionParada;
	}

	/** Null sin parada terminada o sin dato de vueltas. */
	Integer vueltasDesdeParada() {
		return vueltasAlSalir == null || vueltas == null ? null : vueltas - vueltasAlSalir;
	}
}

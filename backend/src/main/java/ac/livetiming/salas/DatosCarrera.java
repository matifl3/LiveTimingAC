package ac.livetiming.salas;

import ac.livetiming.recepcion.AutoTiming;

/** Datos de carrera de un auto (rama 14). Solo lo toca el hilo escritor (C5). */
class DatosCarrera {

	/** Casi detenido: por debajo de esta velocidad en km/h, durante este tiempo, es un posible incidente. */
	private static final double CASI_DETENIDO = 30;
	private static final long ESPERA_DE_INCIDENTE_MS = 3000;
	/** Con un hueco mayor entre muestras no se sabe qué hizo el auto. */
	private static final long HUECO_DE_INCIDENTE_MS = 1500;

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
	/** Posición contra la que se comparan las ganadas y perdidas; null sin fijar. */
	private Integer referencia;
	/** En km/h; null sin dato. */
	private Double velocidadMaxima;
	/** {@code ts} desde el que está casi detenido; null si no lo está. */
	private Long lentoDesde;
	private boolean incidente;

	/** Procesa un timing del auto. El tiempo es el {@code ts} de la app (C11). */
	void aplicar(AutoTiming datos, long ts, boolean largada) {
		boolean sigueConectado = !Boolean.FALSE.equals(datos.conectado());
		Boolean boxes = datos.boxes();
		// Una baja puede ser un dato suelto. Si el historial la confirma, este objeto se reemplaza por uno nuevo.
		if (datos.vueltas() != null && (vueltas == null || datos.vueltas() > vueltas)) {
			vueltas = datos.vueltas();
		}
		if (!sigueConectado) {
			if (enParada) {
				enParada = false;
				duracionParada = null;
			}
			lentoDesde = null;
			incidente = false;
		} else {
			if (enParada && ultimoTs != null && ts - ultimoTs >= Sala.HUECO_DE_PARADA.toMillis()) {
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
				vueltasAlSalir = datos.vueltas() == null ? null : vueltas;
			}
			Double vel = datos.vel();
			if (vel != null && (velocidadMaxima == null || vel > velocidadMaxima)) {
				velocidadMaxima = vel;
			}
			buscarIncidente(vel, boxes, ts, largada);
		}
		if (boxes != null) {
			enBoxes = boxes;
		}
		conectado = sigueConectado;
		ultimoTs = ts;
	}

	private void buscarIncidente(Double vel, Boolean boxes, long ts, boolean largada) {
		if (!largada || Boolean.TRUE.equals(boxes) || vel != null && vel >= CASI_DETENIDO) {
			lentoDesde = null;
			incidente = false;
		} else if (vel == null || boxes == null) {
			// Sin dato no se crea la marca ni se cuenta el tiempo; la que había se conserva.
			lentoDesde = null;
		} else {
			if (lentoDesde == null || ts - ultimoTs > HUECO_DE_INCIDENTE_MS) {
				lentoDesde = ts;
			}
			incidente |= ts - lentoDesde >= ESPERA_DE_INCIDENTE_MS;
		}
	}

	/** Sin pisar, queda la primera que se vio. */
	void fijarReferencia(int posicion, boolean pisar) {
		if (pisar || referencia == null) {
			referencia = posicion;
		}
	}

	/** El emisor nuevo arranca sus {@code ts} de cero: lo que se estaba midiendo se pierde. */
	void emisorReemplazado() {
		if (enParada) {
			duracionParada = null;
		}
		inicioParada = null;
		lentoDesde = null;
		ultimoTs = null;
	}

	boolean enParada() {
		return enParada;
	}

	Integer referencia() {
		return referencia;
	}

	Double velocidadMaxima() {
		return velocidadMaxima;
	}

	boolean incidente() {
		return incidente;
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

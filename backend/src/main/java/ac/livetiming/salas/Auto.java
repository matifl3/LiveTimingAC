package ac.livetiming.salas;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;

/** Un auto del plantel. Solo lo toca el hilo escritor (C5). */
class Auto {

	static final int MINI_SECTORES = 100;

	private final int i;
	private String piloto;
	private String auto;
	private String equipo;
	/** Último piloto no vacío, para saber si cambió (RB-09). */
	private String ultimoNombre;
	private final HistorialVueltas historial = new HistorialVueltas();
	/** Los cruces los llena la rama 6. */
	private final Long[] cruces = new Long[MINI_SECTORES];
	private final Long[] crucesAnteriores = new Long[MINI_SECTORES];
	/** {@code ts} del último timing aplicado; null si todavía no hubo (RB-07). */
	private Long ultimoTs;
	private AutoTiming ultimoTiming;
	/** Último {@code mejor} mayor que 0 y la hora del backend en que llegó, para el desempate (RB-12). */
	private Integer ultimoMejor;
	private Instant horaDelMejor;
	/** Para marcar el dato viejo en la foto (rama 7). */
	private Instant actualizadoEn;

	Auto(int i) {
		this.i = i;
	}

	/** Guarda lo que llegó, tal cual: un null pisa el dato anterior (RB-09). */
	void actualizar(AutoSesion datos) {
		piloto = datos.piloto();
		if (piloto != null && !piloto.isEmpty()) {
			if (ultimoNombre != null && !ultimoNombre.equals(piloto)) {
				historial.reiniciar();
				borrarCruces();
				ultimoMejor = null;
				horaDelMejor = null;
			}
			ultimoNombre = piloto;
		}
		auto = datos.auto();
		equipo = datos.equipo();
	}

	void actualizar(AutoTiming datos, long ts, Instant ahora) {
		ultimoTs = ts;
		ultimoTiming = datos;
		actualizadoEn = ahora;
		if (historial.aplicar(datos.vueltas(), datos.ultima(), ts, ahora)) {
			borrarCruces();
		}
		Integer mejor = datos.mejor();
		if (mejor != null && mejor > 0 && !mejor.equals(ultimoMejor)) {
			ultimoMejor = mejor;
			horaDelMejor = ahora;
		}
	}

	void reiniciarSeguimiento() {
		ultimoTs = null;
		borrarCruces();
	}

	void borrarCruces() {
		Arrays.fill(cruces, null);
		Arrays.fill(crucesAnteriores, null);
	}

	List<Vuelta> vueltas() {
		return historial.vueltas();
	}

	HistorialVueltas historial() {
		return historial;
	}

	Long[] cruces() {
		return cruces;
	}

	Long ultimoTs() {
		return ultimoTs;
	}

	AutoTiming ultimoTiming() {
		return ultimoTiming;
	}

	String ultimoNombre() {
		return ultimoNombre;
	}

	Instant horaDelMejor() {
		return horaDelMejor;
	}

	int i() {
		return i;
	}

	String piloto() {
		return piloto;
	}

	String auto() {
		return auto;
	}

	String equipo() {
		return equipo;
	}
}

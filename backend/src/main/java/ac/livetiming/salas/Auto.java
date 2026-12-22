package ac.livetiming.salas;

import java.time.Instant;

import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;

/** Un auto del plantel. Solo lo toca el hilo escritor (C5). */
class Auto {

	private final int i;
	private String piloto;
	private String auto;
	private String equipo;
	/** {@code ts} del último timing aplicado; null si todavía no hubo (RB-07). */
	private Long ultimoTs;
	private AutoTiming ultimoTiming;
	/** Para marcar el dato viejo en la foto (rama 7). */
	private Instant actualizadoEn;

	Auto(int i) {
		this.i = i;
	}

	/** Guarda lo que llego, tal cual: un null pisa el dato anterior (RB-09). */
	void actualizar(AutoSesion datos) {
		piloto = datos.piloto();
		auto = datos.auto();
		equipo = datos.equipo();
	}

	void actualizar(AutoTiming datos, long ts, Instant ahora) {
		ultimoTs = ts;
		ultimoTiming = datos;
		actualizadoEn = ahora;
	}

	Long ultimoTs() {
		return ultimoTs;
	}

	AutoTiming ultimoTiming() {
		return ultimoTiming;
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

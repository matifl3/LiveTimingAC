package ac.livetiming.salas;

import ac.livetiming.recepcion.AutoSesion;

/** Un auto del plantel. Solo lo toca el hilo escritor (C5). */
class Auto {

	private final int i;
	private String piloto;
	private String auto;
	private String equipo;

	Auto(int i) {
		this.i = i;
	}

	/** Guarda lo que llego, tal cual: un null pisa el dato anterior (RB-09). */
	void actualizar(AutoSesion datos) {
		piloto = datos.piloto();
		auto = datos.auto();
		equipo = datos.equipo();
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

package ac.livetiming.publicacion;

import java.util.List;

/**
 * Las vueltas guardadas de una sala, tal como las lee REST. Es una copia inmutable que arma el hilo escritor
 * (C5): sin la clave ni la IP (C8). Los tiempos van en ms y null es sin dato.
 */
public record VueltasSala(String codigo, String pista, String layout, int tipo, List<Auto> autos) {

	public VueltasSala {
		autos = List.copyOf(autos);
	}

	/** {@code version} es la misma que lleva el auto en la foto. */
	public record Auto(int i, String piloto, String auto, int version, Integer mediana, List<Vuelta> vueltas) {

		public Auto {
			vueltas = List.copyOf(vueltas);
		}
	}

	public record Vuelta(int numero, Integer tiempo, boolean boxes, boolean cuenta) {
	}
}

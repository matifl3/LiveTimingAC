package ac.livetiming.publicacion;

import java.util.List;
import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Cómo terminó una sesión (RB-27), tal como lo lee REST. Es inmutable (C5) y no lleva la clave ni la IP (C8). Los
 * tiempos van en ms y null es sin dato. {@code cierre} es null si no fue una carrera.
 */
public record ResultadoSesion(int numero, String pista, String layout, int tipo, Cierre cierre, List<Auto> autos) {

	private static final int CARRERA = 2;

	public ResultadoSesion {
		autos = List.copyOf(autos);
	}

	/** Las filas de la foto, tal como quedaron. */
	public static ResultadoSesion de(EstadoSala foto, int numero) {
		List<Auto> autos = foto.autos().stream().map(a -> new Auto(a.posicion(), a.piloto(), a.auto(), a.vueltas(),
				a.mejor(), a.gapLider(), a.vueltasDoblado())).toList();
		return new ResultadoSesion(numero, foto.pista(), foto.layout(), foto.tipo(),
				foto.tipo() == CARRERA ? Cierre.SIN_DATOS : null, autos);
	}

	public record Auto(int posicion, String piloto, String auto, Integer vueltas, Integer mejor, Integer gapLider,
			Integer vueltasDoblado) {
	}

	/** {@code SIN_DATOS}: la app no informa quién llegó (RF-20). */
	public enum Cierre {
		SIN_DATOS;

		@JsonValue
		public String valor() {
			return name().toLowerCase(Locale.ROOT);
		}
	}
}

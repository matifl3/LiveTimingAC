package ac.livetiming.publicacion;

import java.util.List;
import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Foto inmutable de una sala para REST y STOMP (RC, C5). No lleva la clave ni la IP (C8). Null es sin dato.
 */
public record EstadoSala(String codigo, Estado estado, Long sinDatosMs, String pista, String layout, Integer tipo,
		List<AutoEstado> autos) {

	public EstadoSala {
		autos = List.copyOf(autos);
	}

	/** Estado de la sala según hace cuánto llegó el último paquete (RB-16). */
	public enum Estado {
		ACTIVA, SIN_DATOS, FINALIZADA, INACTIVA;

		@JsonValue
		public String valor() {
			return name().toLowerCase(Locale.ROOT);
		}
	}
}

package ac.livetiming.publicacion;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Foto inmutable de una sala para REST y STOMP (RC, C5). No lleva la clave ni la IP (C8). Null es sin dato.
 * {@code anterior} es el número del último resultado guardado (RB-27); 0 si no hay.
 */
public record EstadoSala(String codigo, Estado estado, Long sinDatosMs, String pista, String layout, Integer tipo,
		int reinicios, boolean largadaVista, int anterior, List<AutoEstado> autos) {

	/** Lo que se manda de una sala que no existe: solo el estado (RB-21). */
	public static final Map<String, Estado> INACTIVA = Map.of("estado", Estado.INACTIVA);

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

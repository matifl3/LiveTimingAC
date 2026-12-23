package ac.livetiming.salas;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonValue;

/** Estado de un auto en la tabla (RB-12). */
public enum EstadoAuto {
	EN_PISTA, BOXES, DESCONECTADO;

	/** Como viaja en la foto (RC). */
	@JsonValue
	public String valor() {
		return name().toLowerCase(Locale.ROOT);
	}
}

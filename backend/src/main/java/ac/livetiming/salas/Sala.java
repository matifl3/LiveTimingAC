package ac.livetiming.salas;

import java.time.Instant;

/**
 * Estado de una sala. Solo lo toca el hilo escritor (C5). No es un record para que la clave no salga
 * en un {@code toString} (C8).
 */
public class Sala {

	static final int LARGO_CODIGO = 16;

	private final String clave;
	private final String codigo;

	/** IP del emisor (RB-19). Nunca se expone fuera del paquete. */
	private String ipEmisor;

	private final Instant creadaEn;

	Sala(String clave, String ip, Instant creadaEn) {
		this.creadaEn = creadaEn;
		this.ipEmisor = ip;
		this.clave = clave;
		this.codigo = clave.substring(0, LARGO_CODIGO);
	}

	String clave() {
		return clave;
	}

	Instant creadaEn() {
		return creadaEn;
	}

	String ipEmisor() {
		return ipEmisor;
	}

	public String codigo() {
		return codigo;
	}
}

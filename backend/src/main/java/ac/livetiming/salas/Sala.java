package ac.livetiming.salas;

/**
 * Estado de una sala. Solo lo toca el hilo escritor (C5). No es un record para que la clave no salga
 * en un {@code toString} (C8).
 */
public class Sala {

	static final int LARGO_CODIGO = 16;

	private final String clave;
	private final String codigo;

	Sala(String clave) {
		this.clave = clave;
		this.codigo = clave.substring(0, LARGO_CODIGO);
	}

	String clave() {
		return clave;
	}

	public String codigo() {
		return codigo;
	}
}

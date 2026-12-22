package ac.livetiming.recepcion;

/**
 * Paquete de entrada ya validado, con los campos de cabecera comunes del protocolo UDP.
 * {@code parte} y {@code partes} son null cuando el envío entró en un solo datagrama.
 */
public sealed interface Paquete permits PaqueteSesion, PaqueteTiming {

	String sala();

	String emisor();

	long seq();

	Integer parte();

	Integer partes();
}

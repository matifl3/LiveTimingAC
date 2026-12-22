package ac.livetiming.recepcion;

import java.util.List;

/** Paquete {@code sesion} del protocolo UDP. Los textos en null son «sin dato». */
public record PaqueteSesion(
		String sala,
		String emisor,
		long seq,
		Integer parte,
		Integer partes,
		String pista,
		String layout,
		int tipo,
		String servidor,
		List<AutoSesion> autos) implements Paquete {

	public PaqueteSesion {
		autos = List.copyOf(autos);
	}
}

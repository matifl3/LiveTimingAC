package ac.livetiming.recepcion;

import java.util.List;

/** Paquete {@code timing} del protocolo UDP. {@code ts} son los ms desde que arrancó la app. */
public record PaqueteTiming(
		String sala,
		String emisor,
		long seq,
		Integer parte,
		Integer partes,
		long ts,
		List<AutoTiming> autos) implements Paquete {

	public PaqueteTiming {
		autos = List.copyOf(autos);
	}
}

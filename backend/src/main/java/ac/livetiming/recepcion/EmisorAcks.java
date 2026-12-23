package ac.livetiming.recepcion;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ac.livetiming.soporte.ContadoresDiagnostico;

/**
 * Solo envía acks, por el socket del receptor: quién lo recibe lo decide el hilo escritor (RB-02). Como mucho
 * uno por segundo por (sala, emisor).
 */
@Component
public class EmisorAcks {

	private static final Logger LOG = LoggerFactory.getLogger(EmisorAcks.class);

	private final ContadoresDiagnostico contadores;
	private final LimitadorVentana unoPorSegundo;
	private volatile DatagramSocket socket;

	public EmisorAcks(ContadoresDiagnostico contadores, Clock reloj) {
		this.contadores = contadores;
		this.unoPorSegundo = new LimitadorVentana(reloj, 1);
	}

	/** El receptor entrega su socket cuando lo abre. */
	void usar(DatagramSocket abierto) {
		socket = abierto;
	}

	/** Un error se cuenta y no se reintenta: la app sigue mandando y habrá otro. */
	public void enviar(String sala, String emisor, long seq, InetSocketAddress destino) {
		DatagramSocket abierto = socket;
		if (abierto == null || abierto.isClosed() || !unoPorSegundo.permitir(sala + ":" + emisor)) {
			return;
		}
		byte[] datos = ("{\"t\":\"ack\",\"seq\":" + seq + "}").getBytes(StandardCharsets.US_ASCII);
		try {
			abierto.send(new DatagramPacket(datos, datos.length, destino));
		} catch (IOException | RuntimeException e) {
			// El receptor cierra el socket al apagar, antes de que pare el hilo escritor: no es un error.
			if (abierto.isClosed()) {
				return;
			}
			contadores.incrementar(ContadoresDiagnostico.ERRORES_ACK);
			LOG.warn("Error al enviar un ack a {}: {}", destino, e.toString());
		}
	}
}

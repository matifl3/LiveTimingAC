package ac.livetiming.recepcion;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;

/** Los acks (RB-02, PU). Sockets en 127.0.0.1 con puerto del sistema (C11). */
class EmisorAcksTest {

	private static final String SALA = "0123456789abcdeffedcba9876543210";

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final EmisorAcks acks = new EmisorAcks(contadores, reloj);

	@Test
	void maximoUnAckPorSegundoPorSalaYEmisor() throws IOException {
		try (DatagramSocket backend = enLoopback(); DatagramSocket app = enLoopback()) {
			acks.usar(backend);

			enviar("aaaaaaaa", 1, app);
			enviar("aaaaaaaa", 2, app);
			enviar("bbbbbbbb", 3, app);
			// El mismo emisor en otra sala tiene su propio cupo.
			acks.enviar("f".repeat(32), "aaaaaaaa", 5,
					new InetSocketAddress(InetAddress.getLoopbackAddress(), app.getLocalPort()));
			reloj.avanzar(Duration.ofSeconds(1));
			enviar("aaaaaaaa", 4, app);

			assertThat(recibir(app)).isEqualTo("{\"t\":\"ack\",\"seq\":1}");
			assertThat(recibir(app)).as("el 2 no sale; otro emisor sí").isEqualTo("{\"t\":\"ack\",\"seq\":3}");
			assertThat(recibir(app)).as("otra sala sí").isEqualTo("{\"t\":\"ack\",\"seq\":5}");
			assertThat(recibir(app)).isEqualTo("{\"t\":\"ack\",\"seq\":4}");
		}
	}

	@Test
	void elAckSaleDelPuertoDelReceptor() throws IOException {
		ReceptorUdp receptor = new ReceptorUdp(0, new ParserPaquetes(contadores), contadores, reloj,
				(paquete, origen) -> {
				}, acks);
		receptor.start();
		try (DatagramSocket app = enLoopback()) {
			enviar("aaaaaaaa", 1, app);

			DatagramPacket llegado = paquete();
			app.receive(llegado);

			assertThat(llegado.getPort()).isEqualTo(receptor.puertoLocal());
		} finally {
			receptor.stop();
		}
	}

	@Test
	void unFalloAlEnviarElAckSeCuentaYNoCortaElHilo() throws IOException {
		try (DatagramSocket app = enLoopback(); DatagramSocket otro = enLoopback();
				DatagramSocket roto = enLoopback()) {
			// Conectado a otra dirección: enviar a la app falla.
			roto.connect(otro.getLocalSocketAddress());
			acks.usar(roto);

			enviar("aaaaaaaa", 1, app);

			assertThat(contadores.valor(ContadoresDiagnostico.ERRORES_ACK)).isEqualTo(1);
		}
	}

	@Test
	void alApagarNoCuentaErroresDeAck() throws IOException {
		try (DatagramSocket app = enLoopback()) {
			DatagramSocket cerrado = enLoopback();
			cerrado.close();
			acks.usar(cerrado);

			enviar("aaaaaaaa", 1, app);

			assertThat(contadores.valor(ContadoresDiagnostico.ERRORES_ACK)).isZero();
		}
	}

	private void enviar(String emisor, long seq, DatagramSocket app) {
		acks.enviar(SALA, emisor, seq,
				new InetSocketAddress(InetAddress.getLoopbackAddress(), app.getLocalPort()));
	}

	private static DatagramSocket enLoopback() throws IOException {
		DatagramSocket socket = new DatagramSocket(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
		socket.setSoTimeout(5_000);
		return socket;
	}

	private static DatagramPacket paquete() {
		return new DatagramPacket(new byte[256], 256);
	}

	private static String recibir(DatagramSocket socket) throws IOException {
		DatagramPacket llegado = paquete();
		socket.receive(llegado);
		return new String(llegado.getData(), 0, llegado.getLength(), StandardCharsets.US_ASCII);
	}
}

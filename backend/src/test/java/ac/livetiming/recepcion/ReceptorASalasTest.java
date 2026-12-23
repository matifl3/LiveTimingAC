package ac.livetiming.recepcion;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import ac.livetiming.salas.RegistroSalas;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;

/** RF-1 y RB-02 de punta a punta: un datagrama que entra por el socket crea la sala y recibe su ack. */
@SpringBootTest
class ReceptorASalasTest {

	/** Clave propia de este test, porque el contexto de Spring se comparte. */
	private static final String CLAVE = "a1b2c3d4e5f60718293a4b5c6d7e8f90";

	@Autowired
	private ReceptorUdp receptor;

	@Test
	void unSesionPorElSocketCreaLaSalaYRecibeElAck() throws Exception {
		CountDownLatch creada = new CountDownLatch(1);
		// El hilo escritor avisa por el log: se espera sin sleep (C11).
		AppenderBase<ILoggingEvent> oyente = new AppenderBase<>() {
			@Override
			protected void append(ILoggingEvent evento) {
				if (evento.getFormattedMessage().equals("Sala creada: " + CLAVE.substring(0, 16))) {
					creada.countDown();
				}
			}
		};
		oyente.start();
		Logger log = (Logger) LoggerFactory.getLogger(RegistroSalas.class);
		log.addAppender(oyente);
		try (DatagramSocket cliente = new DatagramSocket()) {
			byte[] datos = Datagramas.SESION.replace(Datagramas.CLAVE, CLAVE).getBytes(StandardCharsets.US_ASCII);

			cliente.send(new DatagramPacket(datos, datos.length, InetAddress.getLoopbackAddress(),
					receptor.puertoLocal()));

			assertThat(creada.await(5, TimeUnit.SECONDS)).isTrue();
			DatagramPacket ack = new DatagramPacket(new byte[256], 256);
			cliente.setSoTimeout(5_000);
			cliente.receive(ack);
			assertThat(new String(ack.getData(), 0, ack.getLength(), StandardCharsets.US_ASCII))
					.startsWith("{\"t\":\"ack\",\"seq\":");
		} finally {
			log.detachAppender(oyente);
		}
	}
}

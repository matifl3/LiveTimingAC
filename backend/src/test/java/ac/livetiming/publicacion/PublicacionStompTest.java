package ac.livetiming.publicacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Type;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.salas.PaqueteRecibido;
import ac.livetiming.salas.ProcesadorPaquetes;
import ac.livetiming.soporte.RelojFalso;

/** La foto llega por STOMP al topic de la sala (RB-15). Se espera con colas, sin sleep (C11). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PublicacionStompTest {

	/** El tiempo no corre: la sala no pasa a {@code sin_datos} aunque el runner se trabe (C11). */
	@TestConfiguration
	static class RelojQuieto {

		@Bean
		@Primary
		Clock relojQuieto() {
			return new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
		}
	}

	/** Clave propia de este test, porque el contexto de Spring se comparte. */
	private static final String CLAVE = "5700a1b2c3d4e5f6fedcba9876543210";
	private static final String CODIGO = "5700a1b2c3d4e5f6";

	@LocalServerPort
	private int puerto;

	@Autowired
	private ProcesadorPaquetes procesador;

	private long seq;

	@Test
	void publicaPorStompEnElTopicDeLaSala() throws Exception {
		WebSocketStompClient cliente = new WebSocketStompClient(new StandardWebSocketClient());
		StompSession espectador = conectar(cliente);
		BlockingQueue<String> recibidos = new LinkedBlockingQueue<>();
		// Todo lo que llegó: la espera de abajo consume la cola.
		List<String> todos = new CopyOnWriteArrayList<>();
		espectador.subscribe("/topic/sala/" + CODIGO, new StompFrameHandler() {
			@Override
			public Type getPayloadType(StompHeaders cabeceras) {
				return byte[].class;
			}

			@Override
			public void handleFrame(StompHeaders cabeceras, Object cuerpo) {
				String mensaje = new String((byte[]) cuerpo, StandardCharsets.UTF_8);
				todos.add(mensaje);
				recibidos.add(mensaje);
			}
		});
		try {
			assertThat(esperarFoto(recibidos, "Ana")).contains("\"codigo\":\"" + CODIGO + "\"", "\"estado\":\"activa\"")
					.doesNotContain(CLAVE);

			intentarInyectar(cliente);

			esperarFoto(recibidos, "Beto");
			assertThat(todos).noneMatch(mensaje -> mensaje.contains("INYECTADO"));
		} finally {
			espectador.disconnect();
		}
	}

	/** Otro cliente manda al topic de la sala y espera el error con el que se lo rechaza. */
	private void intentarInyectar(WebSocketStompClient cliente) throws Exception {
		CountDownLatch rechazado = new CountDownLatch(1);
		StompSession intruso = cliente.connectAsync("ws://localhost:" + puerto + "/ws", new StompSessionHandlerAdapter() {
			@Override
			public void handleFrame(StompHeaders cabeceras, Object cuerpo) {
				rechazado.countDown();
			}

			@Override
			public void handleTransportError(StompSession sesion, Throwable error) {
				rechazado.countDown();
			}
		}).get(5, TimeUnit.SECONDS);
		intruso.send("/topic/sala/" + CODIGO, "INYECTADO".getBytes(StandardCharsets.UTF_8));
		rechazado.await(5, TimeUnit.SECONDS);
	}

	private StompSession conectar(WebSocketStompClient cliente) throws Exception {
		return cliente.connectAsync("ws://localhost:" + puerto + "/ws", new StompSessionHandlerAdapter() {
		}).get(5, TimeUnit.SECONDS);
	}

	/** La suscripción es asíncrona: se cambia la sala hasta que llega una foto con ese piloto. */
	private String esperarFoto(BlockingQueue<String> recibidos, String piloto) throws InterruptedException {
		for (int intento = 0; intento < 20; intento++) {
			procesador.encolar(new PaqueteRecibido(new PaqueteSesion(CLAVE, "aaaaaaaa", ++seq, null, null, "monza", "",
					2, "", List.of(new AutoSesion(0, piloto + intento, "tcr", ""))), new InetSocketAddress("127.0.0.1", 9)));
			String foto = recibidos.poll(500, TimeUnit.MILLISECONDS);
			if (foto != null && foto.contains(piloto)) {
				return foto;
			}
		}
		throw new AssertionError("No llegó ninguna foto por STOMP");
	}
}

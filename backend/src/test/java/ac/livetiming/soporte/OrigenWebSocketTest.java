package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * {@code /ws} es solo para el mismo origen (RB-15). Detrás del proxy con TLS el backend ve {@code http} y el
 * navegador manda {@code https}: el origen público se declara en {@code livetiming.origen-publico}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "livetiming.origen-publico=https://timing.ejemplo")
class OrigenWebSocketTest {

	@LocalServerPort
	private int puerto;

	@Test
	void soloAceptaElMismoOrigenEnElWebSocket() throws Exception {
		assertThat(estadoDelHandshake("http://localhost:" + puerto)).as("el propio").isEqualTo(101);
		assertThat(estadoDelHandshake("https://timing.ejemplo")).as("el del proxy").isEqualTo(101);
		assertThat(estadoDelHandshake("https://ajeno.ejemplo")).as("ajeno").isEqualTo(403);
	}

	private int estadoDelHandshake(String origen) throws Exception {
		try (HttpClient cliente = HttpClient.newHttpClient()) {
			WebSocket socket = cliente.newWebSocketBuilder().header("Origin", origen)
					.buildAsync(URI.create("ws://localhost:" + puerto + "/ws"), new WebSocket.Listener() {
					}).orTimeout(5, TimeUnit.SECONDS).join();
			socket.abort();
			return 101;
		} catch (CompletionException e) {
			if (e.getCause() instanceof WebSocketHandshakeException rechazo) {
				return rechazo.getResponse().statusCode();
			}
			throw e;
		}
	}
}

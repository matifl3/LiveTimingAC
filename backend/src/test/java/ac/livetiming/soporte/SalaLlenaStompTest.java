package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.salas.PaqueteRecibido;
import ac.livetiming.salas.ProcesadorPaquetes;

/** Espectadores de punta a punta (RB-18). Se espera con colas, sin sleep (C11). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SalaLlenaStompTest {

	@LocalServerPort
	private int puerto;

	@Autowired
	private ProcesadorPaquetes procesador;

	private long seq;

	@Test
	void elCuartoEspectadorRecibeSalaLlena() throws Exception {
		// Clave propia de cada test, porque el contexto de Spring se comparte.
		String clave = "5a1a11e4a00000000000000000000000";
		try (HttpClient cliente = HttpClient.newHttpClient()) {
			List<Espectador> tres = llenar(cliente, clave, "monza");

			Espectador cuarto = new Espectador(cliente);
			cuarto.suscribir(clave);

			assertThat(cuarto.esperar("sala_llena")).startsWith("ERROR").contains("message:sala_llena");
			// El servidor cierra la conexión rechazada, sin que el cliente haga nada.
			cuarto.cerrado.get(5, TimeUnit.SECONDS);
			tres.forEach(Espectador::cortar);
			cuarto.cortar();
		}
	}

	@Test
	void reinicioConservaEspectadores() throws Exception {
		String clave = "5a1a11e4b00000000000000000000000";
		try (HttpClient cliente = HttpClient.newHttpClient()) {
			List<Espectador> tres = llenar(cliente, clave, "monza");

			// Cambia la pista: la sala se reinicia y los tres reciben la foto nueva sin desconectarse.
			for (Espectador espectador : tres) {
				publicarHasta(clave, "spa", espectador);
			}

			Espectador cuarto = new Espectador(cliente);
			cuarto.suscribir(clave);
			assertThat(cuarto.esperar("sala_llena")).startsWith("ERROR");
			tres.forEach(Espectador::cortar);
			cuarto.cortar();
		}
	}

	/**
	 * Spring procesa todas las tramas de un mensaje, aunque una anterior ya haya cerrado la sesión: ese
	 * SUBSCRIBE no puede ocupar un lugar, porque ya no queda nadie que lo libere.
	 */
	@Test
	void unaSesionCerradaNoOcupaLugar() throws Exception {
		String clave = "5a1a11e4c00000000000000000000000";
		HttpClient cliente = HttpClient.newHttpClient();
		try {
			for (int n = 0; n < 3; n++) {
				Espectador armado = new Espectador(cliente);
				armado.mandar("SEND\ndestination:/x\n\n\0SUBSCRIBE\nid:1\ndestination:/topic/sala/"
						+ clave.substring(0, 16) + "\n\n\0");
				armado.cerrado.get(5, TimeUnit.SECONDS);
			}

			llenar(cliente, clave, "monza");
		} finally {
			cliente.shutdownNow();
		}
	}

	@Test
	void liberaElLugarAlDespedirseAunqueElSocketSigaAbierto() throws Exception {
		String clave = "5a1a11e4d00000000000000000000000";
		HttpClient cliente = HttpClient.newHttpClient();
		try {
			for (Espectador espectador : llenar(cliente, clave, "monza")) {
				espectador.mandar("DISCONNECT\nreceipt:adios\n\n\0");
				espectador.esperar("receipt-id:adios");
			}

			llenar(cliente, clave, "spa");
		} finally {
			cliente.shutdownNow();
		}
	}

	private List<Espectador> llenar(HttpClient cliente, String clave, String pista) throws Exception {
		List<Espectador> tres = List.of(new Espectador(cliente), new Espectador(cliente), new Espectador(cliente));
		for (Espectador espectador : tres) {
			espectador.suscribir(clave);
			// Que le llegue una foto confirma que la suscripción quedó hecha.
			publicarHasta(clave, pista, espectador);
		}
		return tres;
	}

	private void publicarHasta(String clave, String pista, Espectador espectador) throws Exception {
		for (int intento = 0; intento < 20; intento++) {
			procesador.encolar(new PaqueteRecibido(new PaqueteSesion(clave, "aaaaaaaa", ++seq, null, null, pista, "", 2, "",
					List.of(new AutoSesion(0, "Piloto " + seq, "tcr", ""))), new InetSocketAddress("127.0.0.1", 9)));
			String trama = espectador.tramas.poll(500, TimeUnit.MILLISECONDS);
			if (trama != null && trama.contains("\"pista\":\"" + pista + "\"")) {
				return;
			}
		}
		throw new AssertionError("No llegó ninguna foto de " + pista);
	}

	private class Espectador implements WebSocket.Listener {
		private final CompletableFuture<Void> conectado = new CompletableFuture<>();
		private final BlockingQueue<String> tramas = new LinkedBlockingQueue<>();
		private final CompletableFuture<Void> cerrado = new CompletableFuture<>();
		private final StringBuilder parcial = new StringBuilder();
		private final WebSocket socket;

		Espectador(HttpClient cliente) throws Exception {
			socket = cliente.newWebSocketBuilder()
					.buildAsync(URI.create("ws://localhost:" + puerto + "/ws"), this).get(5, TimeUnit.SECONDS);
			socket.sendText("CONNECT\naccept-version:1.2\nhost:localhost\n\n\0", true).get(5, TimeUnit.SECONDS);
			conectado.get(5, TimeUnit.SECONDS);
		}

		void suscribir(String clave) throws Exception {
			mandar("SUBSCRIBE\nid:0\ndestination:/topic/sala/" + clave.substring(0, 16) + "\n\n\0");
		}

		void mandar(String tramas) throws Exception {
			socket.sendText(tramas, true).get(5, TimeUnit.SECONDS);
		}

		/** La primera trama que contenga ese texto, salteando las fotos que sigan en la cola. */
		String esperar(String texto) throws InterruptedException {
			for (int n = 0; n < 50; n++) {
				String trama = tramas.poll(5, TimeUnit.SECONDS);
				if (trama == null) {
					break;
				}
				if (trama.contains(texto)) {
					return trama;
				}
			}
			throw new AssertionError("No llegó " + texto);
		}

		void cortar() {
			socket.abort();
		}

		@Override
		public CompletionStage<?> onClose(WebSocket ws, int estado, String motivo) {
			cerrado.complete(null);
			return null;
		}

		@Override
		public void onError(WebSocket ws, Throwable error) {
			cerrado.complete(null);
		}

		@Override
		public CompletionStage<?> onText(WebSocket ws, CharSequence datos, boolean ultimo) {
			parcial.append(datos);
			if (ultimo) {
				String trama = parcial.toString();
				parcial.setLength(0);
				if (trama.startsWith("CONNECTED")) {
					conectado.complete(null);
				} else {
					tramas.add(trama);
				}
			}
			ws.request(1);
			return null;
		}
	}
}

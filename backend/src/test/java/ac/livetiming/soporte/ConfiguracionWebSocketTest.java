package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;

import ac.livetiming.publicacion.ControlEspectadores;

/** El navegador solo lee: no envía, y se suscribe a una sala por su código exacto (RB-15, RNF-9). */
class ConfiguracionWebSocketTest {

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final ChannelInterceptor filtro = new ConfiguracionWebSocket("", new ControlEspectadores(), contadores)
			.filtroDeClientes();

	@Test
	void rechazaEnviosDeUnCliente() {
		for (String destino : new String[] { "/topic/sala/0123456789abcdef", "/topic/sala/*", "/app/x" }) {
			assertThatThrownBy(() -> pasar(SimpMessageType.MESSAGE, destino)).as(destino)
					.isInstanceOf(MessagingException.class);
		}
	}

	@Test
	void soloPermiteSuscribirseAUnCodigoExacto() {
		assertThat(pasar(SimpMessageType.SUBSCRIBE, "/topic/sala/0123456789abcdef")).isNotNull();

		for (String destino : new String[] { "/topic/sala/*", "/topic/**", "/topic/sala/0123456789abcde?",
				"/topic/sala/{codigo}", "/topic/sala/0123456789ABCDEF", "/topic/sala/0123456789abcde",
				"/topic/sala/0123456789abcdef0", null }) {
			// Cada caso desde otra conexión: en la misma se rechazaría por segunda suscripción, no por el destino.
			assertThatThrownBy(() -> pasar("s" + destino, SimpMessageType.SUBSCRIBE, destino))
					.as(String.valueOf(destino)).hasMessage("Destino no permitido");
		}
	}

	@Test
	void cuentaLosEnviosYSuscripcionesNoPermitidos() {
		assertThatThrownBy(() -> pasar(SimpMessageType.MESSAGE, "/topic/sala/0123456789abcdef"))
				.isInstanceOf(MessagingException.class);
		assertThatThrownBy(() -> pasar(SimpMessageType.SUBSCRIBE, "/topic/**")).isInstanceOf(MessagingException.class);

		assertThat(contadores.valor(ContadoresDiagnostico.SUSCRIPCIONES_RECHAZADAS)).isEqualTo(2);
	}

	@Test
	void dejaPasarLoDemas() {
		assertThat(pasar(SimpMessageType.CONNECT, null)).isNotNull();
		assertThat(pasar(SimpMessageType.DISCONNECT, null)).isNotNull();
		assertThat(pasar(SimpMessageType.HEARTBEAT, null)).isNotNull();
	}

	private Message<?> pasar(SimpMessageType tipo, String destino) {
		return pasar("s", tipo, destino);
	}

	private Message<?> pasar(String sesion, SimpMessageType tipo, String destino) {
		SimpMessageHeaderAccessor cabeceras = SimpMessageHeaderAccessor.create(tipo);
		cabeceras.setSessionId(sesion);
		cabeceras.setSubscriptionId("0");
		if (destino != null) {
			cabeceras.setDestination(destino);
		}
		return filtro.preSend(MessageBuilder.createMessage(new byte[0], cabeceras.getMessageHeaders()), null);
	}
}

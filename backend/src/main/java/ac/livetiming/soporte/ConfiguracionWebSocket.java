package ac.livetiming.soporte;

import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/** STOMP sobre WebSocket puro en {@code /ws}, del mismo origen, con el broker simple en memoria (D9). */
@Configuration
@EnableWebSocketMessageBroker
public class ConfiguracionWebSocket implements WebSocketMessageBrokerConfigurer {

	/** El único destino al que puede suscribirse un cliente: el broker simple acepta comodines. */
	private static final Pattern TOPIC_DE_SALA = Pattern.compile("/topic/sala/[0-9a-f]{16}");

	/** El origen que ve el navegador detrás del proxy con TLS, por ejemplo {@code https://dominio}; vacío sin proxy. */
	private final String origenPublico;

	public ConfiguracionWebSocket(@Value("${livetiming.origen-publico:}") String origenPublico) {
		this.origenPublico = origenPublico;
	}

	@Override
	public void configureClientInboundChannel(ChannelRegistration canal) {
		canal.interceptors(filtroDeClientes());
		// Un solo hilo: con varios, un DISCONNECT puede adelantarse a su SUBSCRIBE y dejarla registrada (RB-15).
		canal.taskExecutor().corePoolSize(1).maxPoolSize(1);
	}

	/** El navegador solo lee: se rechaza todo envío y toda suscripción que no sea a una sala exacta. */
	ChannelInterceptor filtroDeClientes() {
		return new ChannelInterceptor() {
			@Override
			public Message<?> preSend(Message<?> mensaje, MessageChannel canal) {
				SimpMessageType tipo = SimpMessageHeaderAccessor.getMessageType(mensaje.getHeaders());
				if (tipo == SimpMessageType.MESSAGE) {
					throw new MessagingException("Un cliente no puede enviar mensajes");
				}
				if (tipo == SimpMessageType.SUBSCRIBE) {
					String destino = SimpMessageHeaderAccessor.getDestination(mensaje.getHeaders());
					if (destino == null || !TOPIC_DE_SALA.matcher(destino).matches()) {
						throw new MessagingException("Destino no permitido");
					}
				}
				return mensaje;
			}
		};
	}

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registro) {
		var ws = registro.addEndpoint("/ws");
		if (!origenPublico.isBlank()) {
			ws.setAllowedOrigins(origenPublico);
		}
	}

	@Override
	public void configureMessageBroker(MessageBrokerRegistry registro) {
		registro.enableSimpleBroker("/topic");
		// Sin esto, el pool de salida puede entregar al revés dos fotos de la misma sala.
		registro.setPreservePublishOrder(true);
	}
}

package ac.livetiming.soporte;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import ac.livetiming.publicacion.ControlEspectadores;

/** STOMP sobre WebSocket puro en {@code /ws}, del mismo origen, con el broker simple en memoria (D9). */
@Configuration
@EnableWebSocketMessageBroker
public class ConfiguracionWebSocket implements WebSocketMessageBrokerConfigurer {

	/** El único destino al que puede suscribirse un cliente: el broker simple acepta comodines. */
	private static final Pattern TOPIC_DE_SALA = Pattern.compile("/topic/sala/([0-9a-f]{16})");

	/** El origen que ve el navegador detrás del proxy con TLS, por ejemplo {@code https://dominio}; vacío sin proxy. */
	private final String origenPublico;

	private static final long HEARTBEAT_MS = 10_000;

	private TaskScheduler planificador;
	private final ControlEspectadores espectadores;
	private final ContadoresDiagnostico contadores;

	public ConfiguracionWebSocket(@Value("${livetiming.origen-publico:}") String origenPublico,
			ControlEspectadores espectadores, ContadoresDiagnostico contadores) {
		this.origenPublico = origenPublico;
		this.espectadores = espectadores;
		this.contadores = contadores;
	}

	/** El scheduler que Spring ya crea para STOMP; {@code @Lazy} porque sale de esta misma configuración. */
	@Autowired
	void usar(@Lazy @Qualifier("messageBrokerTaskScheduler") TaskScheduler planificador) {
		this.planificador = planificador;
	}

	@Override
	public void configureClientInboundChannel(ChannelRegistration canal) {
		canal.interceptors(filtroDeClientes());
		// Un solo hilo: con varios, un DISCONNECT puede adelantarse a su SUBSCRIBE y dejarla registrada (RB-15).
		canal.taskExecutor().corePoolSize(1).maxPoolSize(1);
	}

	/**
	 * El navegador solo lee: se rechaza todo envío y toda suscripción que no sea a una sala exacta (RB-15), y
	 * las que pasan del tope de espectadores (RB-18). El mensaje de la excepción viaja en la trama {@code ERROR}.
	 */
	ChannelInterceptor filtroDeClientes() {
		return new ChannelInterceptor() {
			@Override
			public Message<?> preSend(Message<?> mensaje, MessageChannel canal) {
				SimpMessageType tipo = SimpMessageHeaderAccessor.getMessageType(mensaje.getHeaders());
				if (tipo == SimpMessageType.MESSAGE) {
					throw prohibido("Un cliente no puede enviar mensajes");
				}
				if (tipo == SimpMessageType.SUBSCRIBE) {
					String destino = SimpMessageHeaderAccessor.getDestination(mensaje.getHeaders());
					Matcher sala = destino == null ? null : TOPIC_DE_SALA.matcher(destino);
					if (sala == null || !sala.matches()) {
						throw prohibido("Destino no permitido");
					}
					if (!suscribir(mensaje, sala.group(1))) {
						return null;
					}
				}
				// También llega el DISCONNECT del cliente, que puede dejar el socket abierto (RB-18).
				if (tipo == SimpMessageType.DISCONNECT) {
					espectadores.cerrar(SimpMessageHeaderAccessor.getSessionId(mensaje.getHeaders()),
							SimpMessageHeaderAccessor.getSessionAttributes(mensaje.getHeaders()));
				}
				if (tipo == SimpMessageType.UNSUBSCRIBE) {
					espectadores.cancelar(SimpMessageHeaderAccessor.getSessionId(mensaje.getHeaders()),
							SimpMessageHeaderAccessor.getSubscriptionId(mensaje.getHeaders()));
				}
				return mensaje;
			}
		};
	}

	/** Falso si la trama es de una sesión ya cerrada y hay que descartarla. */
	private boolean suscribir(Message<?> mensaje, String codigo) {
		ControlEspectadores.Resultado resultado = espectadores.suscribir(
				SimpMessageHeaderAccessor.getSessionId(mensaje.getHeaders()),
				SimpMessageHeaderAccessor.getSessionAttributes(mensaje.getHeaders()),
				SimpMessageHeaderAccessor.getSubscriptionId(mensaje.getHeaders()), codigo);
		if (resultado == ControlEspectadores.Resultado.SALA_LLENA) {
			contadores.incrementar(ContadoresDiagnostico.ESPECTADORES_RECHAZADOS);
			throw new MessagingException("sala_llena");
		}
		if (resultado == ControlEspectadores.Resultado.YA_SUSCRITA) {
			throw prohibido("Ya hay una suscripción en esta conexión");
		}
		return resultado != ControlEspectadores.Resultado.SESION_CERRADA;
	}

	private MessagingException prohibido(String motivo) {
		contadores.incrementar(ContadoresDiagnostico.SUSCRIPCIONES_RECHAZADAS);
		return new MessagingException(motivo);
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
		// El broker da por muerta la conexión que calla 3 intervalos: libera su lugar en 40 s como máximo (RB-18).
		registro.enableSimpleBroker("/topic")
				.setHeartbeatValue(new long[] { HEARTBEAT_MS, HEARTBEAT_MS })
				.setTaskScheduler(planificador);
		// Sin esto, el pool de salida puede entregar al revés dos fotos de la misma sala.
		registro.setPreservePublishOrder(true);
	}
}

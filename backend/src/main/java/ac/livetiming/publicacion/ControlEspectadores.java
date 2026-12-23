package ac.livetiming.publicacion;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Hasta 3 conexiones STOMP suscritas por código (RB-18). Cuenta por código, exista o no la sala, así que no mira
 * las salas. Lo llaman los hilos del WebSocket: mapas concurrentes del JDK, sin locks (C5).
 */
@Component
public class ControlEspectadores {

	static final int MAXIMO = 3;

	public enum Resultado {
		ACEPTADA, SALA_LLENA, YA_SUSCRITA, SESION_CERRADA
	}

	/** Atributo de la sesión WebSocket que dice que ya se cerró. Se va con la sesión: no hay nada que limpiar. */
	private static final String CERRADA = "livetiming.cerrada";

	private record Suscripcion(String codigo, String id) {
	}

	/** La suscripción de cada conexión: tiene una sola. */
	private final Map<String, Suscripcion> porSesion = new ConcurrentHashMap<>();
	/** Las conexiones suscritas a cada código; la entrada se borra al quedar vacía. */
	private final Map<String, Set<String>> porCodigo = new ConcurrentHashMap<>();

	/**
	 * Todo lo de una sesión pasa por {@code porSesion.compute}: así un cierre desde otro hilo no puede caer entre
	 * el control y el registro, que dejaría un lugar tomado para siempre.
	 */
	public Resultado suscribir(String sesion, Map<String, Object> atributos, String id, String codigo) {
		Resultado[] resultado = new Resultado[1];
		porSesion.compute(sesion, (s, actual) -> {
			if (atributos != null && atributos.containsKey(CERRADA)) {
				resultado[0] = Resultado.SESION_CERRADA;
				return actual;
			}
			if (actual != null) {
				resultado[0] = Resultado.YA_SUSCRITA;
				return actual;
			}
			// compute es atómico: dos que llegan juntos no pueden tomar el último lugar.
			Set<String> sesiones = porCodigo.compute(codigo, (c, anteriores) -> {
				Set<String> nuevas = anteriores == null ? new HashSet<>() : new HashSet<>(anteriores);
				if (nuevas.size() < MAXIMO) {
					nuevas.add(sesion);
				}
				return nuevas;
			});
			boolean entra = sesiones.contains(sesion);
			resultado[0] = entra ? Resultado.ACEPTADA : Resultado.SALA_LLENA;
			return entra ? new Suscripcion(codigo, id) : null;
		});
		return resultado[0];
	}

	/** Libera el lugar si ese id es la suscripción de la conexión. */
	public void cancelar(String sesion, String id) {
		porSesion.computeIfPresent(sesion, (s, actual) -> {
			if (!actual.id().equals(id)) {
				return actual;
			}
			liberar(sesion, actual);
			return null;
		});
	}

	/**
	 * La conexión se despidió o se cerró: libera su lugar y no le deja tomar otro. Spring puede seguir
	 * entregando tramas de esa sesión después de cerrarla.
	 */
	public void cerrar(String sesion, Map<String, Object> atributos) {
		porSesion.compute(sesion, (s, actual) -> {
			if (atributos != null) {
				atributos.put(CERRADA, true);
			}
			if (actual != null) {
				liberar(sesion, actual);
			}
			return null;
		});
	}

	/** Cubre también los cortes sin aviso: Spring publica el evento al cerrarse la conexión. */
	@EventListener
	public void alDesconectar(SessionDisconnectEvent evento) {
		cerrar(evento.getSessionId(), SimpMessageHeaderAccessor.getSessionAttributes(evento.getMessage().getHeaders()));
	}

	private void liberar(String sesion, Suscripcion suscripcion) {
		porCodigo.computeIfPresent(suscripcion.codigo(), (c, actuales) -> {
			Set<String> nuevas = new HashSet<>(actuales);
			nuevas.remove(sesion);
			return nuevas.isEmpty() ? null : nuevas;
		});
	}
}

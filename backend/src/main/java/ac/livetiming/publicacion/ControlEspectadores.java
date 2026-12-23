package ac.livetiming.publicacion;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Hasta 3 conexiones STOMP suscritas por código (RB-18). Cuenta por código, exista o no la sala, así que no mira
 * las salas. Lo llaman los hilos del WebSocket: mapas concurrentes del JDK, sin locks (C5).
 */
@Component
public class ControlEspectadores {

	static final int MAXIMO = 3;

	public enum Resultado {
		ACEPTADA, SALA_LLENA, YA_SUSCRITA
	}

	private record Suscripcion(String codigo, String id) {
	}

	/** La suscripción de cada conexión: tiene una sola. */
	private final Map<String, Suscripcion> porSesion = new ConcurrentHashMap<>();
	/** Las conexiones suscritas a cada código; la entrada se borra al quedar vacía. */
	private final Map<String, Set<String>> porCodigo = new ConcurrentHashMap<>();

	public Resultado suscribir(String sesion, String id, String codigo) {
		if (porSesion.putIfAbsent(sesion, new Suscripcion(codigo, id)) != null) {
			return Resultado.YA_SUSCRITA;
		}
		// compute es atómico: dos que llegan juntos no pueden tomar el último lugar.
		Set<String> sesiones = porCodigo.compute(codigo, (c, actuales) -> {
			Set<String> nuevas = actuales == null ? new HashSet<>() : new HashSet<>(actuales);
			if (nuevas.size() < MAXIMO) {
				nuevas.add(sesion);
			}
			return nuevas;
		});
		if (sesiones.contains(sesion)) {
			return Resultado.ACEPTADA;
		}
		porSesion.remove(sesion);
		return Resultado.SALA_LLENA;
	}
}

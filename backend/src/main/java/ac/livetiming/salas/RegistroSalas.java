package ac.livetiming.salas;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.soporte.ContadoresDiagnostico;

/** Las salas en memoria (RB-03, RB-04). Solo las crea y las busca el hilo escritor (C5). */
public class RegistroSalas {

	private static final Logger LOG = LoggerFactory.getLogger(RegistroSalas.class);

	private final Map<String, Sala> porClave = new ConcurrentHashMap<>();
	private final Map<String, Sala> porCodigo = new ConcurrentHashMap<>();
	private final ContadoresDiagnostico contadores;

	RegistroSalas(ContadoresDiagnostico contadores) {
		this.contadores = contadores;
	}

	/**
	 * La sala del paquete. Un {@code sesion} de una clave nueva la crea; un {@code timing} de una clave
	 * desconocida se ignora y se cuenta como {@code sala_desconocida}.
	 */
	Optional<Sala> salaPara(Paquete paquete) {
		Sala sala = porClave.get(paquete.sala());
		if (sala == null && paquete instanceof PaqueteSesion) {
			sala = new Sala(paquete.sala());
			porClave.put(sala.clave(), sala);
			porCodigo.put(sala.codigo(), sala);
			LOG.info("Sala creada: {}", sala.codigo());
		}
		if (sala == null) {
			contadores.incrementar(ContadoresDiagnostico.SALA_DESCONOCIDA);
		}
		return Optional.ofNullable(sala);
	}

	Optional<Sala> porClave(String clave) {
		return Optional.ofNullable(porClave.get(clave));
	}

	Optional<Sala> porCodigo(String codigo) {
		return Optional.ofNullable(porCodigo.get(codigo));
	}

	int cantidad() {
		return porClave.size();
	}
}

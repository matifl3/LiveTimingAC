package ac.livetiming.salas;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.publicacion.ResultadoSesion;
import ac.livetiming.publicacion.VueltasSala;
import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.soporte.ContadoresDiagnostico;

/** Las salas en memoria (RB-03, RB-04). Solo las crea y las busca el hilo escritor (C5). */
@Component
public class RegistroSalas {

	static final int MAXIMO_SALAS = 200;
	static final int MAXIMO_POR_IP = 5;
	static final Duration VIDA_MAXIMA = Duration.ofHours(12);
	/** Sin paquetes aceptados durante esto, la sala se borra (RB-17). */
	static final Duration SILENCIO_MAXIMO = Duration.ofMinutes(10);

	private static final Logger LOG = LoggerFactory.getLogger(RegistroSalas.class);

	private final Map<String, Sala> porClave = new ConcurrentHashMap<>();
	private final Map<String, Sala> porCodigo = new ConcurrentHashMap<>();
	private final ContadoresDiagnostico contadores;

	private final Clock reloj;

	public RegistroSalas(ContadoresDiagnostico contadores, Clock reloj) {
		this.reloj = reloj;
		this.contadores = contadores;
	}

	/**
	 * La sala del paquete. Un {@code sesion} de una clave nueva la crea; un {@code timing} de una clave
	 * desconocida se ignora y se cuenta como {@code sala_desconocida}.
	 */
	Optional<Sala> salaPara(Paquete paquete, String ip) {
		Sala sala = porClave.get(paquete.sala());
		if (sala != null && Duration.between(sala.creadaEn(), reloj.instant()).compareTo(VIDA_MAXIMA) >= 0) {
			borrar(sala);
			LOG.info("Sala cerrada por el tope de 12 horas: {}", sala.codigo());
			sala = null;
		} else if (sala != null && vencida(sala)) {
			// Todavía no la borró el Tick: el paquete se trata como de una clave desconocida.
			borrar(sala);
			LOG.info("Sala borrada por inactividad: {}", sala.codigo());
			sala = null;
		}
		if (sala != null) {
			return Optional.of(sala);
		}
		if (!(paquete instanceof PaqueteSesion)) {
			contadores.incrementar(ContadoresDiagnostico.SALA_DESCONOCIDA);
			return Optional.empty();
		}
		if (!Sala.tipoSoportado(((PaqueteSesion) paquete).tipo())) {
			contadores.incrementar(ContadoresDiagnostico.TIPO_NO_SOPORTADO);
			return Optional.empty();
		}
		return crear(paquete.sala(), ip);
	}

	private Optional<Sala> crear(String clave, String ip) {
		if (porCodigo.containsKey(clave.substring(0, Sala.LARGO_CODIGO))) {
			contadores.incrementar(ContadoresDiagnostico.CODIGO_DUPLICADO);
			return Optional.empty();
		}
		// Cuentan todas las salas que existen, activas o no, y solo se controla al crear (RB-03).
		if (porClave.size() >= MAXIMO_SALAS
				|| porClave.values().stream().filter(s -> ip.equals(s.ipEmisor())).count() >= MAXIMO_POR_IP) {
			contadores.incrementar(ContadoresDiagnostico.SALAS_RECHAZADAS);
			return Optional.empty();
		}
		Sala sala = new Sala(clave, ip, reloj.instant(), contadores);
		porClave.put(sala.clave(), sala);
		porCodigo.put(sala.codigo(), sala);
		LOG.info("Sala creada: {}", sala.codigo());
		return Optional.of(sala);
	}

	/** Aplica un paquete recibido y dice si se aceptó (RB-02). */
	boolean aplicar(PaqueteRecibido recibido) {
		String ip = recibido.origen().getHostString();
		Optional<Sala> sala = salaPara(recibido.paquete(), ip);
		return sala.isPresent() && sala.get().aplicar(recibido.paquete(), ip, reloj.instant());
	}

	/** Borra las salas que llevan 10 minutos sin paquetes (RB-17). */
	void borrarVencidas() {
		porClave.values().stream().filter(this::vencida).toList().forEach(sala -> {
			borrar(sala);
			LOG.info("Sala borrada por inactividad: {}", sala.codigo());
		});
	}

	/** La hora del reloj con el que trabaja el hilo escritor. */
	Instant ahora() {
		return reloj.instant();
	}

	/** La foto de cada sala, por código. */
	Map<String, EstadoSala> fotos() {
		Instant ahora = reloj.instant();
		porCodigo.values().forEach(Sala::avanzarCarrera);
		Map<String, EstadoSala> fotos = porCodigo.values().stream()
				.collect(Collectors.toMap(Sala::codigo, sala -> sala.foto(ahora)));
		porCodigo.values().forEach(sala -> sala.recordar(fotos.get(sala.codigo()), ahora));
		return fotos;
	}

	/** El resultado de la sesión anterior de las salas que tienen uno, por código. */
	Map<String, ResultadoSesion> anteriores() {
		return porCodigo.values().stream().filter(sala -> sala.anterior() != null)
				.collect(Collectors.toMap(Sala::codigo, Sala::anterior));
	}

	/** Las vueltas de cada sala, por código. */
	Map<String, VueltasSala> vueltas() {
		return porCodigo.values().stream().collect(Collectors.toMap(Sala::codigo, Sala::vueltas));
	}

	private boolean vencida(Sala sala) {
		return sala.silencio(reloj.instant()).compareTo(SILENCIO_MAXIMO) >= 0;
	}

	private void borrar(Sala sala) {
		porClave.remove(sala.clave());
		porCodigo.remove(sala.codigo());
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

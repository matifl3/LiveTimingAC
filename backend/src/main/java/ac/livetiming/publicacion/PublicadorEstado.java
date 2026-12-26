package ac.livetiming.publicacion;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import ac.livetiming.soporte.ContadoresDiagnostico;

/**
 * Publicación de las fotos (RB-15, RB-21). En cada Tick guarda las que lee REST y las envía; una sala que dejó
 * de existir se avisa como inactiva una sola vez. Solo el hilo escritor llama a {@link #publicar}.
 */
@Component
public class PublicadorEstado {

	private static final Logger LOG = LoggerFactory.getLogger(PublicadorEstado.class);
	/** Con la sala sin datos se vuelve a publicar cada tanto, para que avance «sin datos hace N s». */
	private static final Duration REPETIR_SIN_DATOS = Duration.ofSeconds(1);

	private record Publicada(EstadoSala contenido, Instant en) {
	}

	private final BiConsumer<String, Object> envio;
	private final Clock reloj;
	private final ContadoresDiagnostico contadores;
	/** Lo último publicado de cada código; solo lo toca el hilo escritor. */
	private final Map<String, Publicada> publicadas = new HashMap<>();
	/** Se reemplaza entero: REST solo lee. */
	private volatile Map<String, EstadoSala> fotos = Map.of();

	/** Igual que las fotos: se reemplaza entero y REST solo lee. */
	private volatile Map<String, VueltasSala> vueltas = Map.of();
	private volatile Map<String, ResultadoSesion> anteriores = Map.of();

	@Autowired
	public PublicadorEstado(SimpMessagingTemplate stomp, Clock reloj, ContadoresDiagnostico contadores) {
		this((codigo, mensaje) -> stomp.convertAndSend("/topic/sala/" + codigo, mensaje), reloj, contadores);
	}

	public PublicadorEstado(BiConsumer<String, Object> envio, Clock reloj, ContadoresDiagnostico contadores) {
		this.envio = envio;
		this.reloj = reloj;
		this.contadores = contadores;
	}

	/** Recibe la foto de cada sala que existe, por código. */
	public void publicar(Map<String, EstadoSala> nuevas) {
		fotos = Map.copyOf(nuevas);
		publicadas.keySet().removeIf(codigo -> {
			boolean borrada = !nuevas.containsKey(codigo);
			if (borrada) {
				enviar(codigo, EstadoSala.INACTIVA);
			}
			return borrada;
		});
		Instant ahora = reloj.instant();
		nuevas.forEach((codigo, foto) -> {
			// sinDatosMs corre solo: no cuenta como cambio.
			EstadoSala contenido = new EstadoSala(foto.codigo(), foto.estado(), null, foto.pista(), foto.layout(),
					foto.tipo(), foto.reinicios(), foto.largadaVista(), foto.anterior(), foto.autos());
			Publicada anterior = publicadas.get(codigo);
			boolean repetir = anterior != null && foto.estado() == EstadoSala.Estado.SIN_DATOS
					&& Duration.between(anterior.en(), ahora).compareTo(REPETIR_SIN_DATOS) >= 0;
			if (anterior == null || repetir || !anterior.contenido().equals(contenido)) {
				publicadas.put(codigo, new Publicada(contenido, ahora));
				enviar(codigo, foto);
			}
		});
	}

	/** Un error no corta al hilo escritor ni se reintenta. */
	private void enviar(String codigo, Object mensaje) {
		try {
			envio.accept(codigo, mensaje);
		} catch (RuntimeException e) {
			contadores.incrementar(ContadoresDiagnostico.ERRORES_PUBLICACION);
			LOG.warn("Error al publicar la sala {}: {}", codigo, e.toString());
		}
	}

	/** Recibe las vueltas de cada sala que existe, por código. No se envían: se leen por REST. */
	public void publicarVueltas(Map<String, VueltasSala> nuevas) {
		vueltas = Map.copyOf(nuevas);
	}

	public Optional<VueltasSala> vueltas(String codigo) {
		return Optional.ofNullable(vueltas.get(codigo));
	}

	/** El último resultado de las salas que tienen uno, por código. Se lee por REST. */
	public void publicarAnteriores(Map<String, ResultadoSesion> nuevos) {
		anteriores = Map.copyOf(nuevos);
	}

	public Optional<ResultadoSesion> anterior(String codigo) {
		return Optional.ofNullable(anteriores.get(codigo));
	}

	public Optional<EstadoSala> foto(String codigo) {
		return Optional.ofNullable(fotos.get(codigo));
	}
}

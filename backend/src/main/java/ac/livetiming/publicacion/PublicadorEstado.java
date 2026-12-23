package ac.livetiming.publicacion;

import java.time.Clock;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import ac.livetiming.soporte.ContadoresDiagnostico;

/**
 * Publicación de las fotos (RB-15, RB-21). En cada Tick guarda las que lee REST y las envía; una sala que dejó
 * de existir se avisa como inactiva una sola vez. Solo el hilo escritor llama a {@link #publicar}.
 */
@Component
public class PublicadorEstado {

	private final BiConsumer<String, Object> envio;
	private final Clock reloj;
	private final ContadoresDiagnostico contadores;
	/** Códigos ya publicados; solo los toca el hilo escritor. */
	private final Set<String> publicadas = new HashSet<>();
	/** Se reemplaza entero: REST solo lee. */
	private volatile Map<String, EstadoSala> fotos = Map.of();

	@Autowired
	public PublicadorEstado(Clock reloj, ContadoresDiagnostico contadores) {
		this((codigo, mensaje) -> {
		}, reloj, contadores);
	}

	public PublicadorEstado(BiConsumer<String, Object> envio, Clock reloj, ContadoresDiagnostico contadores) {
		this.envio = envio;
		this.reloj = reloj;
		this.contadores = contadores;
	}

	/** Recibe la foto de cada sala que existe, por código. */
	public void publicar(Map<String, EstadoSala> nuevas) {
		fotos = Map.copyOf(nuevas);
		publicadas.removeIf(codigo -> {
			boolean borrada = !nuevas.containsKey(codigo);
			if (borrada) {
				envio.accept(codigo, EstadoSala.INACTIVA);
			}
			return borrada;
		});
		nuevas.forEach((codigo, foto) -> {
			publicadas.add(codigo);
			envio.accept(codigo, foto);
		});
	}

	public Optional<EstadoSala> foto(String codigo) {
		return Optional.ofNullable(fotos.get(codigo));
	}
}

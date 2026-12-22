package ac.livetiming.recepcion;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import ac.livetiming.soporte.ContadoresDiagnostico;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Convierte el texto de un datagrama en un {@link Paquete}, según «Validación en el backend» de la spec.
 * Un paquete inválido se descarta y se cuenta; nunca se corrige ni se completa (C7).
 */
@Component
public class ParserPaquetes {

	private final JsonMapper json = JsonMapper.builder().build();
	private final ContadoresDiagnostico contadores;

	public ParserPaquetes(ContadoresDiagnostico contadores) {
		this.contadores = contadores;
	}

	/** Devuelve el paquete, o vacío si es inválido (y en ese caso suma a {@code invalidos}). */
	public Optional<Paquete> parsear(String texto) {
		try {
			JsonNode raiz = json.readTree(texto);
			return Optional.of(switch (raiz.get("t").stringValue()) {
				case "sesion" -> sesion(raiz);
				case "timing" -> timing(raiz);
				default -> throw new PaqueteInvalido();
			});
		} catch (PaqueteInvalido | JacksonException e) {
			contadores.incrementar(ContadoresDiagnostico.INVALIDOS);
			return Optional.empty();
		}
	}

	private PaqueteSesion sesion(JsonNode raiz) {
		List<AutoSesion> autos = new ArrayList<>();
		for (JsonNode auto : raiz.get("autos").values()) {
			autos.add(new AutoSesion(auto.get("i").intValue(), texto(auto, "piloto"), texto(auto, "auto"),
					texto(auto, "equipo")));
		}
		return new PaqueteSesion(raiz.get("sala").stringValue(), raiz.get("emisor").stringValue(),
				raiz.get("seq").longValue(), entero(raiz, "parte"), entero(raiz, "partes"), texto(raiz, "pista"),
				texto(raiz, "layout"), raiz.get("tipo").intValue(), texto(raiz, "servidor"), autos);
	}

	private PaqueteTiming timing(JsonNode raiz) {
		List<AutoTiming> autos = new ArrayList<>();
		for (JsonNode auto : raiz.get("autos").values()) {
			autos.add(new AutoTiming(auto.get("i").intValue(), entero(auto, "pos"), entero(auto, "posVivo"),
					entero(auto, "vueltas"), numero(auto, "spline"), numero(auto, "x"), numero(auto, "z"),
					numero(auto, "vel"), entero(auto, "actual"), entero(auto, "ultima"), entero(auto, "mejor"),
					booleano(auto, "boxes"), booleano(auto, "conectado")));
		}
		return new PaqueteTiming(raiz.get("sala").stringValue(), raiz.get("emisor").stringValue(),
				raiz.get("seq").longValue(), entero(raiz, "parte"), entero(raiz, "partes"), raiz.get("ts").longValue(),
				autos);
	}

	private static Double numero(JsonNode nodo, String campo) {
		JsonNode valor = nodo.get(campo);
		return valor == null || valor.isNull() ? null : valor.doubleValue();
	}

	private static Boolean booleano(JsonNode nodo, String campo) {
		JsonNode valor = nodo.get(campo);
		return valor == null || valor.isNull() ? null : valor.booleanValue();
	}

	private static String texto(JsonNode nodo, String campo) {
		JsonNode valor = nodo.get(campo);
		return valor == null || valor.isNull() ? null : valor.stringValue();
	}

	private static Integer entero(JsonNode nodo, String campo) {
		JsonNode valor = nodo.get(campo);
		return valor == null || valor.isNull() ? null : valor.intValue();
	}

	/** Corta el parseo de un paquete inválido. Sin traza: es un caso esperado y frecuente. */
	private static final class PaqueteInvalido extends RuntimeException {
		PaqueteInvalido() {
			super(null, null, false, false);
		}
	}
}

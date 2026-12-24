package ac.livetiming.recepcion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import ac.livetiming.soporte.ContadoresDiagnostico;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Convierte el texto de un datagrama en un {@link Paquete}, según «Validación en el backend» de la spec.
 * Un paquete inválido se descarta y se cuenta; nunca se corrige ni se completa (C7).
 */
@Component
public class ParserPaquetes {

	static final int LARGO_MAXIMO_TEXTO = 64;
	/** Los servidores online usan nombres largos, con el campeonato y la fecha. */
	static final int LARGO_MAXIMO_SERVIDOR = 256;
	static final int PARTES_MAXIMAS = 64;
	static final int I_MAXIMO = 63;

	private static final Pattern SALA = Pattern.compile("[0-9a-f]{32}");
	private static final Pattern EMISOR = Pattern.compile("[0-9a-f]{8}");

	/** Rechaza claves repetidas y texto después del objeto. Los campos desconocidos se ignoran. */
	private final JsonMapper json = JsonMapper.builder()
			.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
			.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
			.build();
	private final ContadoresDiagnostico contadores;

	public ParserPaquetes(ContadoresDiagnostico contadores) {
		this.contadores = contadores;
	}

	/** Devuelve el paquete, o vacío si es inválido (y en ese caso suma a {@code invalidos}). */
	public Optional<Paquete> parsear(String texto) {
		try {
			if (texto.isEmpty() || texto.charAt(0) != '{') {
				throw new PaqueteInvalido();
			}
			JsonNode raiz = json.readTree(texto);
			if (!raiz.isObject()) {
				throw new PaqueteInvalido();
			}
			Cabecera cabecera = cabecera(raiz);
			return Optional.of(switch (textoExacto(raiz, "t")) {
				case "sesion" -> sesion(raiz, cabecera);
				case "timing" -> timing(raiz, cabecera);
				default -> throw new PaqueteInvalido();
			});
		} catch (PaqueteInvalido | JacksonException e) {
			contadores.incrementar(ContadoresDiagnostico.INVALIDOS);
			return Optional.empty();
		}
	}

	// ---------- cabecera ----------

	private record Cabecera(String sala, String emisor, long seq, Integer parte, Integer partes) {
	}

	private static Cabecera cabecera(JsonNode raiz) {
		String sala = conPatron(raiz.get("sala"), SALA);
		String emisor = conPatron(raiz.get("emisor"), EMISOR);
		long seq = enteroEntre(raiz.get("seq"), 1, Long.MAX_VALUE);
		JsonNode parte = raiz.get("parte");
		JsonNode partes = raiz.get("partes");
		if (parte == null && partes == null) {
			return new Cabecera(sala, emisor, seq, null, null);
		}
		int total = (int) enteroEntre(partes, 2, PARTES_MAXIMAS);
		return new Cabecera(sala, emisor, seq, (int) enteroEntre(parte, 0, total - 1), total);
	}

	private PaqueteSesion sesion(JsonNode raiz, Cabecera c) {
		String pista = textoDeCabecera(raiz, "pista", LARGO_MAXIMO_TEXTO);
		String layout = textoDeCabecera(raiz, "layout", LARGO_MAXIMO_TEXTO);
		String servidor = textoDeCabecera(raiz, "servidor", LARGO_MAXIMO_SERVIDOR);
		int tipo = (int) enteroEntre(raiz.get("tipo"), Integer.MIN_VALUE, Integer.MAX_VALUE);
		List<AutoSesion> autos = autos(raiz, auto -> new AutoSesion(i(auto), textoDeAuto(auto, "piloto"),
				textoDeAuto(auto, "auto"), textoDeAuto(auto, "equipo")), AutoSesion::i);
		return new PaqueteSesion(c.sala(), c.emisor(), c.seq(), c.parte(), c.partes(), pista, layout, tipo, servidor,
				autos);
	}

	private PaqueteTiming timing(JsonNode raiz, Cabecera c) {
		long ts = enteroEntre(raiz.get("ts"), 0, Long.MAX_VALUE);
		List<AutoTiming> autos = autos(raiz, auto -> new AutoTiming(i(auto), enteroDeAuto(auto, "pos"),
				enteroDeAuto(auto, "posVivo"), enteroDeAuto(auto, "vueltas"), numeroDeAuto(auto, "spline", 0, 1),
				numeroDeAuto(auto, "x", -Double.MAX_VALUE, Double.MAX_VALUE),
				numeroDeAuto(auto, "z", -Double.MAX_VALUE, Double.MAX_VALUE),
				numeroDeAuto(auto, "vel", 0, Double.MAX_VALUE), enteroDeAuto(auto, "actual"),
				enteroDeAuto(auto, "ultima"), enteroDeAuto(auto, "mejor"), booleanoDeAuto(auto, "boxes"),
				booleanoDeAuto(auto, "conectado")), AutoTiming::i);
		return new PaqueteTiming(c.sala(), c.emisor(), c.seq(), c.parte(), c.partes(), ts, autos);
	}

	// ---------- validaciones de la cabecera: si fallan, el paquete entero es inválido ----------

	private static String textoExacto(JsonNode raiz, String campo) {
		JsonNode valor = raiz.get(campo);
		if (valor == null || !valor.isString()) {
			throw new PaqueteInvalido();
		}
		return valor.stringValue();
	}

	private static String conPatron(JsonNode valor, Pattern patron) {
		if (valor == null || !valor.isString() || !patron.matcher(valor.stringValue()).matches()) {
			throw new PaqueteInvalido();
		}
		return valor.stringValue();
	}

	/** Entero JSON (sin parte decimal ni exponente) dentro del rango, ambos extremos incluidos. */
	private static long enteroEntre(JsonNode valor, long minimo, long maximo) {
		if (valor == null || !valor.isIntegralNumber() || !valor.canConvertToLong()) {
			throw new PaqueteInvalido();
		}
		long numero = valor.longValue();
		if (numero < minimo || numero > maximo) {
			throw new PaqueteInvalido();
		}
		return numero;
	}

	/** Campo obligatorio: texto de hasta {@code maximo} caracteres, o null. */
	private static String textoDeCabecera(JsonNode raiz, String campo, int maximo) {
		JsonNode valor = raiz.get(campo);
		if (valor == null) {
			throw new PaqueteInvalido();
		}
		if (valor.isNull()) {
			return null;
		}
		if (!valor.isString() || largo(valor.stringValue()) > maximo) {
			throw new PaqueteInvalido();
		}
		return valor.stringValue();
	}

	private static Iterable<JsonNode> arreglo(JsonNode raiz, String campo) {
		JsonNode valor = raiz.get(campo);
		if (valor == null || !valor.isArray()) {
			throw new PaqueteInvalido();
		}
		return valor.values();
	}

	/** Largo en caracteres (puntos de código), ya decodificados los escapes \\uXXXX. */
	private static int largo(String texto) {
		return texto.codePointCount(0, texto.length());
	}

	// ---------- autos: si uno falla, se descarta solo ese auto ----------

	/**
	 * Arma los autos válidos. Un auto inválido o con un {@code i} repetido se descarta y se cuenta.
	 * Si el paquete traía autos y no quedó ninguno, el paquete entero es inválido.
	 */
	private <A> List<A> autos(JsonNode raiz, Function<JsonNode, A> armar, Function<A, Integer> id) {
		List<A> autos = new ArrayList<>();
		Set<Integer> vistos = new HashSet<>();
		int recibidos = 0;
		for (JsonNode nodo : arreglo(raiz, "autos")) {
			recibidos++;
			try {
				if (!nodo.isObject()) {
					throw new AutoInvalido();
				}
				A auto = armar.apply(nodo);
				if (!vistos.add(id.apply(auto))) {
					throw new AutoInvalido();
				}
				autos.add(auto);
			} catch (AutoInvalido e) {
				contadores.incrementar(ContadoresDiagnostico.AUTOS_DESCARTADOS);
			}
		}
		if (recibidos > 0 && autos.isEmpty()) {
			throw new PaqueteInvalido();
		}
		return autos;
	}

	private static int i(JsonNode auto) {
		Integer i = enteroDeAuto(auto, "i");
		if (i == null || i > I_MAXIMO) {
			throw new AutoInvalido();
		}
		return i;
	}

	/** Entero mayor o igual a 0 que entra en un int, o null si falta o viene en null. */
	private static Integer enteroDeAuto(JsonNode auto, String campo) {
		JsonNode valor = auto.get(campo);
		if (valor == null || valor.isNull()) {
			return null;
		}
		if (!valor.isIntegralNumber() || !valor.canConvertToInt() || valor.intValue() < 0) {
			throw new AutoInvalido();
		}
		return valor.intValue();
	}

	private static Double numeroDeAuto(JsonNode auto, String campo, double minimo, double maximo) {
		JsonNode valor = auto.get(campo);
		if (valor == null || valor.isNull()) {
			return null;
		}
		if (!valor.isNumber() || valor.doubleValue() < minimo || valor.doubleValue() > maximo) {
			throw new AutoInvalido();
		}
		return valor.doubleValue();
	}

	private static Boolean booleanoDeAuto(JsonNode auto, String campo) {
		JsonNode valor = auto.get(campo);
		if (valor == null || valor.isNull()) {
			return null;
		}
		if (!valor.isBoolean()) {
			throw new AutoInvalido();
		}
		return valor.booleanValue();
	}

	private static String textoDeAuto(JsonNode auto, String campo) {
		JsonNode valor = auto.get(campo);
		if (valor == null || valor.isNull()) {
			return null;
		}
		if (!valor.isString() || largo(valor.stringValue()) > LARGO_MAXIMO_TEXTO) {
			throw new AutoInvalido();
		}
		return valor.stringValue();
	}

	/** Descarta un solo auto. Sin traza, como {@link PaqueteInvalido}. */
	private static final class AutoInvalido extends RuntimeException {
		AutoInvalido() {
			super(null, null, false, false);
		}
	}

	/** Corta el parseo de un paquete inválido. Sin traza: es un caso esperado y frecuente. */
	private static final class PaqueteInvalido extends RuntimeException {
		PaqueteInvalido() {
			super(null, null, false, false);
		}
	}
}

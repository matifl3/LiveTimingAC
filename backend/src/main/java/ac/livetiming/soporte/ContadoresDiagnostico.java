package ac.livetiming.soporte;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

/**
 * Contadores del diagnóstico (RNF-8): cada descarte se cuenta acá, sin librerías de métricas (C7).
 * Son atómicos porque los incrementan varios hilos. El resumen periódico en el log llega en la rama 8.
 */
@Component
public class ContadoresDiagnostico {

	public static final String RECIBIDOS = "recibidos";
	public static final String INVALIDOS = "invalidos";
	public static final String AUTOS_DESCARTADOS = "autos_descartados";
	public static final String LIMITADOS_IP = "limitados_ip";
	public static final String LIMITADOS_EMISOR = "limitados_emisor";
	public static final String TIMING_COLA = "timing_cola";
	public static final String SALA_DESCONOCIDA = "sala_desconocida";
	public static final String SALAS_RECHAZADAS = "salas_rechazadas";
	public static final String CODIGO_DUPLICADO = "codigo_duplicado";
	public static final String SESION_OBSOLETOS = "sesion_obsoletos";
	public static final String TIMING_VIEJO = "timing_viejo";
	public static final String RONDAS_INCOMPLETAS = "rondas_incompletas";
	public static final String AUTO_SIN_PLANTEL = "auto_sin_plantel";
	public static final String EMISOR_DUPLICADO = "emisor_duplicado";
	public static final String TIPO_NO_SOPORTADO = "tipo_no_soportado";
	public static final String ACEPTADOS = "aceptados";
	public static final String ERRORES_ACK = "errores_ack";
	public static final String ERRORES_PUBLICACION = "errores_publicacion";
	public static final String LIMITADOS_REST = "limitados_rest";
	public static final String ESPECTADORES_RECHAZADOS = "espectadores_rechazados";
	public static final String SUSCRIPCIONES_RECHAZADAS = "suscripciones_rechazadas";

	/** Siempre aparecen en el resumen, en este orden, aunque valgan 0. */
	private static final List<String> FIJOS = List.of(RECIBIDOS, INVALIDOS, AUTOS_DESCARTADOS, LIMITADOS_IP,
			LIMITADOS_EMISOR, TIMING_COLA, SALA_DESCONOCIDA,
			SALAS_RECHAZADAS,
			CODIGO_DUPLICADO,
			SESION_OBSOLETOS,
			TIMING_VIEJO,
			RONDAS_INCOMPLETAS,
			AUTO_SIN_PLANTEL,
			EMISOR_DUPLICADO,
			TIPO_NO_SOPORTADO,
			ACEPTADOS,
			ERRORES_ACK,
			ERRORES_PUBLICACION,
			LIMITADOS_REST,
			ESPECTADORES_RECHAZADOS,
			SUSCRIPCIONES_RECHAZADAS);

	private final Map<String, AtomicLong> contadores = new ConcurrentHashMap<>();

	public void incrementar(String nombre) {
		contadores.computeIfAbsent(nombre, n -> new AtomicLong()).incrementAndGet();
	}

	public long valor(String nombre) {
		AtomicLong contador = contadores.get(nombre);
		return contador == null ? 0 : contador.get();
	}

	/** Una línea «nombre=valor» con los contadores fijos y después los demás, en orden alfabético. */
	public String resumen() {
		String fijos = FIJOS.stream().map(n -> n + "=" + valor(n)).collect(Collectors.joining(" "));
		String otros = contadores.keySet().stream().filter(n -> !FIJOS.contains(n)).sorted()
				.map(n -> n + "=" + valor(n)).collect(Collectors.joining(" "));
		return otros.isEmpty() ? fijos : fijos + " " + otros;
	}
}

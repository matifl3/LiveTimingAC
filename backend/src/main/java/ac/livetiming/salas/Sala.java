package ac.livetiming.salas;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import ac.livetiming.publicacion.AutoEstado;
import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.publicacion.ResultadoSesion;
import ac.livetiming.publicacion.VueltasSala;
import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;
import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;

/**
 * Estado de una sala. Solo lo toca el hilo escritor (C5). No es un record para que la clave no salga
 * en un {@code toString} (C8).
 */
public class Sala {

	static final int LARGO_CODIGO = 16;
	private static final int CARRERA = 2;
	static final Duration SILENCIO_DE_EMISOR = Duration.ofSeconds(5);
	/** Sin paquetes aceptados desde acá, la sala queda sin datos, y desde el otro, finalizada (RB-16). */
	private static final Duration SIN_DATOS_DESDE = Duration.ofSeconds(3);
	private static final Duration FINALIZADA_DESDE = Duration.ofMinutes(2);
	/** Un auto sin actualizar hace más que esto es dato viejo (RB-15). */
	private static final Duration DATO_VIEJO = Duration.ofMillis(1500);

	/** Sin datos del auto durante una parada por este tiempo, su duración ya no se sabe (RF-8). */
	static final Duration HUECO_DE_PARADA = Duration.ofSeconds(3);

	private final String clave;
	private final String codigo;

	/** IP del emisor (RB-19). Nunca se expone fuera del paquete. */
	private String ipEmisor;

	private final Instant creadaEn;

	private final ContadoresDiagnostico contadores;
	private final Map<Integer, Auto> plantel = new TreeMap<>();
	/** Vueltas de cada lugar al reiniciar: el juego puede seguir mandándolas un rato en la sesión nueva. */
	private final Map<Integer, Integer> vueltasAntesDelReinicio = new HashMap<>();
	/** Cabecera tal como llegó en el último sesion. */
	private String pista;
	private String layout;
	private String servidor;
	private int tipo = -1;
	private final SesionAnterior sesionAnterior = new SesionAnterior();
	/** Qué se vio de la largada; solo avanza en carrera (rama 14). */
	private Largada largada = Largada.DESCONOCIDA;
	/** Último valor con dato, contra el que se decide el reinicio (RB-10). */
	private String referenciaPista;
	private String referenciaLayout;
	private String referenciaServidor;
	private Integer referenciaTipo;
	/** Por un tipo no soportado no se aplican los timing (RB-11). */
	private boolean pausada;
	/** Cuántas veces se borró el plantel, para que la página sepa que las vueltas ya no son las mismas. */
	private int reinicios;
	/** Emisor del último paquete aceptado. */
	private String emisorActivo;
	private Instant ultimoPaqueteEmisorEn;
	/** Ronda de sesion: las partes de un envío comparten {@code seq - parte}. Null si no hay. */
	private Long ultimaRonda;
	private final Set<Integer> partesRonda = new HashSet<>();
	private int totalPartes;
	/** Los {@code i} que aparecieron en la ronda actual. */
	private final Set<Integer> vistosRonda = new HashSet<>();

	Sala(String clave, String ip, Instant creadaEn, ContadoresDiagnostico contadores) {
		this.contadores = contadores;
		this.creadaEn = creadaEn;
		this.ipEmisor = ip;
		this.clave = clave;
		this.codigo = clave.substring(0, LARGO_CODIGO);
	}

	String clave() {
		return clave;
	}

	Instant creadaEn() {
		return creadaEn;
	}

	String ipEmisor() {
		return ipEmisor;
	}

	/** -1 desconocido, 0 práctica, 1 qualy y 2 carrera. */
	static boolean tipoSoportado(int tipo) {
		return tipo >= -1 && tipo <= 2;
	}

	/** Aplica un paquete de esta sala y dice si se aceptó (RB-02). */
	boolean aplicar(Paquete paquete, String ip, Instant ahora) {
		boolean otroEmisor = emisorActivo != null && !paquete.emisor().equals(emisorActivo);
		if (otroEmisor && Duration.between(ultimoPaqueteEmisorEn, ahora).compareTo(SILENCIO_DE_EMISOR) <= 0) {
			contadores.incrementar(ContadoresDiagnostico.EMISOR_DUPLICADO);
			return false;
		}
		boolean aceptado = switch (paquete) {
			case PaqueteSesion sesion -> aplicarSesion(sesion, otroEmisor);
			case PaqueteTiming timing -> aplicarTiming(timing, ahora, otroEmisor);
		};
		// Un paquete rechazado no cambia al emisor ni su hora (RB-02).
		if (aceptado) {
			emisorActivo = paquete.emisor();
			ultimoPaqueteEmisorEn = ahora;
			ipEmisor = ip;
		}
		return aceptado;
	}

	/** Cuánto hace del último paquete aceptado. */
	Duration silencio(Instant ahora) {
		return Duration.between(ultimoPaqueteEmisorEn == null ? creadaEn : ultimoPaqueteEmisorEn, ahora);
	}

	/** El estado no se guarda: sale de cuánto hace que no llegan paquetes (RB-16). */
	EstadoSala.Estado estado(Instant ahora) {
		Duration silencio = silencio(ahora);
		if (silencio.compareTo(SIN_DATOS_DESDE) < 0) {
			return EstadoSala.Estado.ACTIVA;
		}
		return silencio.compareTo(FINALIZADA_DESDE) < 0 ? EstadoSala.Estado.SIN_DATOS : EstadoSala.Estado.FINALIZADA;
	}

	/** En cada {@code Tick}, con el plantel entero: un timing llega partido en varios datagramas. */
	void avanzarCarrera() {
		if (tipoConfirmado() != CARRERA) {
			return;
		}
		if (Largada.esNuevaLargada(autos())) {
			archivar();
			autos().forEach(Auto::volverALargar);
		} else if (Largada.algunoSigueCorriendo(autos())) {
			autos().forEach(Auto::marcarBajaSuelta);
		}
		Largada siguiente = Largada.paso(largada, autos());
		if (siguiente == Largada.EN_GRILLA && largadaEnCurso()) {
			autos().forEach(Auto::reiniciarCarrera);
		}
		largada = siguiente;
		// Si falta la posición de alguno, las de los demás están corridas y la referencia quedaría mal para siempre.
		if (largada == Largada.DESCONOCIDA || !Largada.todosConPosicion(autos())) {
			return;
		}
		// En la grilla queda el último orden antes de que alguien se mueva.
		boolean pisar = Largada.todosEnGrilla(autos());
		for (Fila fila : Clasificador.clasificar(this)) {
			// Un desconectado está al final de la tabla: esa no es su posición.
			if (fila.estado() != EstadoAuto.DESCONECTADO) {
				fila.auto().carrera().fijarReferencia(fila.posicion(), pisar);
			}
		}
	}

	/** Guarda el resultado si alguien completó una vuelta; las de la sesión anterior no cuentan (RF-17). */
	private void archivar() {
		if (autos().stream().anyMatch(Auto::corrio)) {
			sesionAnterior.archivar();
		} else {
			sesionAnterior.descartar();
		}
	}

	private boolean largadaEnCurso() {
		return tipoConfirmado() == CARRERA && (largada == Largada.VISTA || largada == Largada.NO_VISTA);
	}

	/** Con cada foto, por si es la última de la sesión (RB-27). */
	void recordar(EstadoSala foto, Instant ahora) {
		sesionAnterior.enCadaTick(foto, ahora);
	}

	/** El resultado guardado; null si no hay. */
	ResultadoSesion anterior() {
		return sesionAnterior.guardada();
	}

	Largada largada() {
		return largada;
	}

	/** La foto inmutable para REST y STOMP (RB-15, RC): sin la clave ni la IP (C8). */
	EstadoSala foto(Instant ahora) {
		EstadoSala.Estado estado = estado(ahora);
		Long sinDatosMs = estado == EstadoSala.Estado.ACTIVA ? null : silencio(ahora).toMillis();
		List<Fila> filas = Clasificador.clasificar(this);
		List<Gap> gaps = CalculadorGaps.calcular(filas, tipoConfirmado());
		// La mejor de las filas visibles; con empate se marcan todas.
		Integer mejorGlobal = filas.stream().map(fila -> mejor(fila.auto())).filter(Objects::nonNull)
				.min(Integer::compare).orElse(null);
		List<AutoEstado> autos = new ArrayList<>();
		for (int n = 0; n < filas.size(); n++) {
			autos.add(enLaFoto(filas.get(n), gaps.get(n), mejorGlobal, tipoConfirmado() == CARRERA, ahora));
		}
		boolean largadaVista = tipoConfirmado() == CARRERA && (largada == Largada.EN_GRILLA || largada == Largada.VISTA);
		return new EstadoSala(codigo, estado, sinDatosMs, referenciaPista, referenciaLayout, tipoConfirmado(), reinicios,
				largadaVista, sesionAnterior.numero(), autos);
	}

	/** Las vueltas de los autos que tienen historial y nombre; si el actual está vacío, el último que tuvo. */
	VueltasSala vueltas() {
		List<VueltasSala.Auto> autos = new ArrayList<>();
		for (Auto auto : plantel.values()) {
			HistorialVueltas historial = auto.historial();
			String nombre = auto.piloto() == null || auto.piloto().isEmpty() ? auto.ultimoNombre() : auto.piloto();
			if (nombre != null && !auto.vueltas().isEmpty()) {
				autos.add(new VueltasSala.Auto(auto.i(), nombre, auto.auto(), historial.version(),
						historial.ritmo().mediana(), historial.copia()));
			}
		}
		return new VueltasSala(codigo, referenciaPista, referenciaLayout, tipoConfirmado(), autos);
	}

	/** Las vueltas y los tiempos son los del juego; un tiempo 0 es «sin tiempo». */
	private static AutoEstado enLaFoto(Fila fila, Gap gap, Integer mejorGlobal, boolean carrera, Instant ahora) {
		Auto auto = fila.auto();
		AutoTiming datos = auto.ultimoTiming();
		boolean viejo = auto.actualizadoEn() == null
				|| Duration.between(auto.actualizadoEn(), ahora).compareTo(DATO_VIEJO) > 0;
		Integer ultima = datos == null ? null : tiempo(datos.ultima());
		Integer mejor = mejor(auto);
		DatosCarrera propios = auto.carrera();
		Integer cambioPosicion = !carrera || propios.referencia() == null || fila.estado() == EstadoAuto.DESCONECTADO
				? null : propios.referencia() - fila.posicion();
		Double velocidad = propios.velocidadMaxima();
		// Sin datos desde hace rato, el tiempo de una parada abierta ya no es su duración (RF-8).
		boolean paradaCortada = propios.enParada() && (auto.actualizadoEn() == null
				|| Duration.between(auto.actualizadoEn(), ahora).compareTo(HUECO_DE_PARADA) >= 0);
		return new AutoEstado(auto.i(), fila.posicion(), fila.piloto(), auto.auto(),
				datos == null ? null : datos.vueltas(), ultima, mejor, gap.gapLider(), gap.intervalo(), gap.vueltasDoblado(),
				fila.estado(), viejo, mejor != null && mejor.equals(mejorGlobal), ultima != null && ultima.equals(mejor),
				auto.historial().ritmo().promedio(), auto.historial().version(), cambioPosicion,
				carrera ? propios.paradas() : null, carrera && !paradaCortada ? propios.duracionParada() : null,
				carrera ? propios.vueltasDesdeParada() : null,
				velocidad == null ? null : (int) Math.round(velocidad), carrera && propios.incidente(),
				datos == null ? null : datos.spline());
	}

	private static Integer mejor(Auto auto) {
		return auto.ultimoTiming() == null ? null : tiempo(auto.ultimoTiming().mejor());
	}

	private static Integer tiempo(Integer ms) {
		return ms == null || ms <= 0 ? null : ms;
	}

	private boolean aplicarSesion(PaqueteSesion sesion, boolean reemplazo) {
		int parte = sesion.parte() == null ? 0 : sesion.parte();
		long ronda = sesion.seq() - parte;
		if (!reemplazo && ultimaRonda != null
				&& (ronda < ultimaRonda || ronda == ultimaRonda && partesRonda.contains(parte))) {
			contadores.incrementar(ContadoresDiagnostico.SESION_OBSOLETOS);
			return false;
		}
		if (!tipoSoportado(sesion.tipo())) {
			pausada = true;
			contadores.incrementar(ContadoresDiagnostico.TIPO_NO_SOPORTADO);
			return false;
		}
		pausada = false;
		if (reemplazo) {
			reemplazarEmisor();
		}
		if (ultimaRonda == null || ronda != ultimaRonda) {
			if (partesRonda.size() < totalPartes) {
				contadores.incrementar(ContadoresDiagnostico.RONDAS_INCOMPLETAS);
			}
			partesRonda.clear();
			vistosRonda.clear();
			totalPartes = sesion.partes() == null ? 1 : sesion.partes();
			ultimaRonda = ronda;
			// La primera parte que llega de la ronda decide: todas repiten la cabecera (RB-08).
			evaluarReinicio(sesion);
		}
		partesRonda.add(parte);
		pista = sesion.pista();
		layout = sesion.layout();
		servidor = sesion.servidor();
		tipo = sesion.tipo();
		upsert(sesion.autos());
		sesion.autos().forEach(a -> vistosRonda.add(a.i()));
		// Un piloto se borra solo tras una ronda completa en la que ya no aparece (RB-09).
		if (partesRonda.size() == totalPartes) {
			plantel.keySet().retainAll(vistosRonda);
		}
		return true;
	}

	/** Se acepta si actualiza al menos un auto (RB-02). */
	private boolean aplicarTiming(PaqueteTiming timing, Instant ahora, boolean reemplazo) {
		if (pausada) {
			contadores.incrementar(ContadoresDiagnostico.TIPO_NO_SOPORTADO);
			return false;
		}
		// Solo reemplaza si va a quedar aceptado.
		if (reemplazo && timing.autos().stream().anyMatch(a -> plantel.containsKey(a.i()))) {
			reemplazarEmisor();
		}
		if (timing.autos().isEmpty()) {
			contadores.incrementar(ContadoresDiagnostico.AUTO_SIN_PLANTEL);
		}
		boolean aplicado = false;
		for (AutoTiming datos : timing.autos()) {
			Auto auto = plantel.get(datos.i());
			if (auto == null) {
				contadores.incrementar(ContadoresDiagnostico.AUTO_SIN_PLANTEL);
				continue;
			}
			if (auto.ultimoTs() != null && timing.ts() < auto.ultimoTs()) {
				contadores.incrementar(ContadoresDiagnostico.TIMING_VIEJO);
				continue;
			}
			auto.actualizar(datos, timing.ts(), ahora);
			auto.carrera().aplicar(datos, timing.ts(), largadaEnCurso());
			aplicado = true;
		}
		return aplicado;
	}

	/** Borra plantel, historial y cruces; conserva código y clave (RB-10). */
	private void evaluarReinicio(PaqueteSesion sesion) {
		String nuevoServidor = sesion.servidor() == null || sesion.servidor().isEmpty() ? null : sesion.servidor();
		// El -1 (desconocido) no es un valor con dato.
		Integer nuevoTipo = sesion.tipo() >= 0 ? sesion.tipo() : null;
		if (cambio(referenciaTipo, nuevoTipo) || cambio(referenciaPista, sesion.pista()) || cambio(referenciaLayout, sesion.layout())
				|| cambio(referenciaServidor, nuevoServidor)) {
			archivar();
			vueltasAntesDelReinicio.clear();
			plantel.forEach((i, auto) -> vueltasAntesDelReinicio.put(i, auto.historial().vueltasContadas()));
			plantel.clear();
			largada = Largada.DESCONOCIDA;
			reinicios++;
		}
		referenciaPista = sesion.pista() != null ? sesion.pista() : referenciaPista;
		referenciaLayout = sesion.layout() != null ? sesion.layout() : referenciaLayout;
		referenciaServidor = nuevoServidor != null ? nuevoServidor : referenciaServidor;
		referenciaTipo = nuevoTipo != null ? nuevoTipo : referenciaTipo;
	}

	private static boolean cambio(Object anterior, Object nuevo) {
		return anterior != null && nuevo != null && !anterior.equals(nuevo);
	}

	/** El emisor nuevo arranca sus ts y sus rondas de cero; las vueltas se conservan (RB-06). */
	private void reemplazarEmisor() {
		ultimaRonda = null;
		plantel.values().forEach(Auto::reiniciarSeguimiento);
	}

	private void upsert(List<AutoSesion> autos) {
		for (AutoSesion datos : autos) {
			plantel.computeIfAbsent(datos.i(), i -> new Auto(i, vueltasAntesDelReinicio.get(i))).actualizar(datos);
		}
	}

	/** El último 0, 1 o 2 que se recibió; -1 si nunca hubo uno (RB-12). */
	int tipoConfirmado() {
		return referenciaTipo == null ? -1 : referenciaTipo;
	}

	Collection<Auto> autos() {
		return plantel.values();
	}

	List<Integer> indices() {
		return List.copyOf(plantel.keySet());
	}

	Auto auto(int i) {
		return plantel.get(i);
	}

	String pista() {
		return pista;
	}

	int tipo() {
		return tipo;
	}

	public String codigo() {
		return codigo;
	}
}

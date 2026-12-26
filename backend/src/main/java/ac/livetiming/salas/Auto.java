package ac.livetiming.salas;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;

/** Un auto del plantel. Solo lo toca el hilo escritor (C5). */
class Auto {

	static final int MINI_SECTORES = 100;

	private final int i;
	private String piloto;
	private String auto;
	private String equipo;
	/** Último piloto no vacío, para saber si cambió (RB-09). */
	private String ultimoNombre;
	private final HistorialVueltas historial = new HistorialVueltas();
	/** Si le bajaron las vueltas, ya confirmado (RB-13), y todavía no completó otra. */
	private boolean bajaron;
	/** Esa baja fue de este auto solo: los demás siguieron con sus vueltas. */
	private boolean bajaSuelta;
	/** Las que tenía antes de empezar otra sesión, hasta la primera cuenta de la nueva; null si no hay. */
	private Integer vueltasDeAntes;
	/** Vueltas de la sesión anterior que el juego sigue mandando: no son de esta. */
	private int heredadas;
	/** Paradas, velocidad máxima, incidente y referencia (rama 14). */
	private DatosCarrera carrera = new DatosCarrera();
	/** Último cruce de cada borde y el de la vuelta anterior (RB-14). */
	private final Cruce[] cruces = new Cruce[MINI_SECTORES];
	private final Cruce[] crucesAnteriores = new Cruce[MINI_SECTORES];
	/** Última muestra con distancia, para interpolar el cruce; null si no hay. */
	private Muestra muestra;
	/** Último borde registrado, contando desde la vuelta 0; null si no hay. Solo se registran posteriores. */
	private Long ultimoBorde;
	/** {@code ts} del último timing aplicado; null si todavía no hubo (RB-07). */
	private Long ultimoTs;
	private AutoTiming ultimoTiming;
	/** Último {@code mejor} mayor que 0 y la hora del backend en que llegó, para el desempate (RB-12). */
	private Integer ultimoMejor;
	private Instant horaDelMejor;
	/** Para marcar el dato viejo en la foto (rama 7). */
	private Instant actualizadoEn;

	Auto(int i) {
		this(i, null);
	}

	Auto(int i, Integer vueltasDeAntes) {
		this.i = i;
		this.vueltasDeAntes = vueltasDeAntes;
	}

	/** Guarda lo que llegó, tal cual: un null pisa el dato anterior (RB-09). */
	void actualizar(AutoSesion datos) {
		piloto = datos.piloto();
		if (piloto != null && !piloto.isEmpty()) {
			if (ultimoNombre != null && !ultimoNombre.equals(piloto)) {
				historial.reiniciar();
				bajaron = false;
				reiniciarCarrera();
				borrarCruces();
				ultimoMejor = null;
				horaDelMejor = null;
				// Lo que llegó era del piloto anterior.
				ultimoTiming = null;
				actualizadoEn = null;
			}
			ultimoNombre = piloto;
		}
		auto = datos.auto();
		equipo = datos.equipo();
	}

	void actualizar(AutoTiming datos, long ts, Instant ahora) {
		ultimoTs = ts;
		ultimoTiming = datos;
		actualizadoEn = ahora;
		Integer antes = historial.vueltasContadas();
		boolean corria = corrio();
		if (historial.aplicar(datos.vueltas(), datos.ultima(), datos.boxes(), ts, ahora)) {
			borrarCruces();
			reiniciarCarrera();
			// Si solo se van las heredadas, el juego está terminando de borrar la sesión anterior.
			bajaron = corria;
			bajaSuelta = false;
			heredadas = 0;
		} else if (antes != null && historial.vueltasContadas() > antes) {
			bajaron = false;
		} else if (antes == null && historial.vueltasContadas() != null) {
			int primeras = historial.vueltasContadas();
			heredadas = vueltasDeAntes != null && vueltasDeAntes > 0 && primeras >= vueltasDeAntes ? primeras : 0;
			vueltasDeAntes = null;
		}
		// Una baja sin confirmar puede ser un dato suelto: tampoco cuenta para los cruces (RB-14).
		Integer contadas = historial.vueltasContadas();
		if (datos.vueltas() == null || contadas == null || datos.vueltas() >= contadas) {
			CalculadorGaps.registrarCruces(this, datos.vueltas(), datos.spline(), ts);
		}
		Integer mejor = datos.mejor();
		if (mejor != null && mejor > 0 && !mejor.equals(ultimoMejor)) {
			ultimoMejor = mejor;
			horaDelMejor = ahora;
		}
	}

	/** Empieza otra carrera. A quien le bajaron las vueltas ya se le borró todo; falta el desconectado. */
	void volverALargar() {
		if (!bajaron) {
			vueltasDeAntes = historial.vueltasContadas();
			historial.reiniciar();
			reiniciarCarrera();
			borrarCruces();
		}
		bajaron = false;
	}

	/** Si completó alguna vuelta en esta sesión, aunque después le hayan bajado. */
	boolean corrio() {
		return bajaron || historial.vueltasContadas() != null && historial.vueltasContadas() > heredadas;
	}

	void marcarBajaSuelta() {
		bajaSuelta = bajaron;
	}

	boolean bajaSuelta() {
		return bajaSuelta;
	}

	boolean bajaronSusVueltas() {
		return bajaron;
	}

	void reiniciarSeguimiento() {
		ultimoTs = null;
		carrera.emisorReemplazado();
		borrarCruces();
	}

	void reiniciarCarrera() {
		carrera = new DatosCarrera();
	}

	DatosCarrera carrera() {
		return carrera;
	}

	void borrarCruces() {
		Arrays.fill(cruces, null);
		Arrays.fill(crucesAnteriores, null);
		muestra = null;
		ultimoBorde = null;
	}

	List<Vuelta> vueltas() {
		return historial.vueltas();
	}

	HistorialVueltas historial() {
		return historial;
	}

	Cruce[] cruces() {
		return cruces;
	}

	Cruce[] crucesAnteriores() {
		return crucesAnteriores;
	}

	Muestra muestra() {
		return muestra;
	}

	void muestra(Muestra nueva) {
		muestra = nueva;
	}

	Long ultimoBorde() {
		return ultimoBorde;
	}

	void ultimoBorde(long borde) {
		ultimoBorde = borde;
	}

	Long ultimoTs() {
		return ultimoTs;
	}

	AutoTiming ultimoTiming() {
		return ultimoTiming;
	}

	String ultimoNombre() {
		return ultimoNombre;
	}

	Instant actualizadoEn() {
		return actualizadoEn;
	}

	Instant horaDelMejor() {
		return horaDelMejor;
	}

	int i() {
		return i;
	}

	String piloto() {
		return piloto;
	}

	String auto() {
		return auto;
	}

	String equipo() {
		return equipo;
	}
}

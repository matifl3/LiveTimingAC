package ac.livetiming.salas;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import ac.livetiming.publicacion.AutoEstado;
import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.publicacion.ResultadoSesion;

/** El resultado de la última sesión de una sala (RB-27). Solo lo toca el hilo escritor (C5). */
class SesionAnterior {

	/** Al cambiar de sesión el juego puede borrar los datos antes de avisar: hasta acá vale lo de antes (RF-21). */
	static final Duration ESPERA_DEL_AVISO = Duration.ofSeconds(10);

	/** Si alguien conserva sus vueltas pasado este tiempo, no fue un borrado: se reconectó un piloto. */
	static final Duration ESPERA_DE_LOS_DEMAS = Duration.ofSeconds(2);

	/** La última foto buena de la sesión en curso; null si no hay. */
	private EstadoSala actual;
	/** Los {@code i} a los que les faltan datos que {@code actual} tiene, y cuándo se sumó el último. */
	private final Set<Integer> perdieron = new HashSet<>();
	private Instant bajaDesde;
	/** Null hasta que termina una sesión con vueltas. */
	private ResultadoSesion guardada;
	/** Cuántos resultados se guardaron, para que la página sepa cuándo volver a pedirlo. */
	private int numero;

	/** Recuerda la foto, salvo que a algún piloto se le hayan borrado las vueltas o el tiempo. */
	void enCadaTick(EstadoSala foto, Instant ahora) {
		Set<Integer> bajas = actual == null ? Set.of() : bajas(foto);
		if (!bajas.isEmpty()) {
			if (perdieron.addAll(bajas)) {
				bajaDesde = ahora;
			}
			Duration espera = algunoConserva(foto, bajas) ? ESPERA_DE_LOS_DEMAS : ESPERA_DEL_AVISO;
			if (Duration.between(bajaDesde, ahora).compareTo(espera) < 0) {
				return;
			}
		}
		perdieron.clear();
		actual = foto;
	}

	/** La sesión terminó. Sin ninguna vuelta completada se conserva el resultado que había (RF-17). */
	void archivar() {
		if (actual != null && actual.autos().stream().anyMatch(a -> a.vueltas() != null && a.vueltas() > 0)) {
			numero++;
			guardada = ResultadoSesion.de(actual, numero);
		}
		descartar();
	}

	/** La sesión terminó sin nada que guardar. */
	void descartar() {
		actual = null;
		perdieron.clear();
	}

	private Set<Integer> bajas(EstadoSala foto) {
		return actual.autos().stream()
				.filter(antes -> foto.autos().stream().anyMatch(ahora -> mismo(antes, ahora) && perdio(antes, ahora)))
				.map(AutoEstado::i).collect(Collectors.toSet());
	}

	/** Un desconectado no cuenta: el juego puede dejarle los datos viejos. */
	private boolean algunoConserva(EstadoSala foto, Set<Integer> bajas) {
		return actual.autos().stream().filter(antes -> !bajas.contains(antes.i()))
				.filter(antes -> antes.mejor() != null || antes.vueltas() != null && antes.vueltas() > 0)
				.anyMatch(antes -> foto.autos().stream()
						.anyMatch(ahora -> mismo(antes, ahora) && ahora.estado() != EstadoAuto.DESCONECTADO));
	}

	private static boolean mismo(AutoEstado antes, AutoEstado ahora) {
		return ahora.i() == antes.i() && ahora.piloto().equals(antes.piloto());
	}

	private static boolean perdio(AutoEstado antes, AutoEstado ahora) {
		boolean vueltas = antes.vueltas() != null && (ahora.vueltas() == null || ahora.vueltas() < antes.vueltas());
		return vueltas || antes.mejor() != null && ahora.mejor() == null;
	}

	ResultadoSesion guardada() {
		return guardada;
	}

	int numero() {
		return numero;
	}
}

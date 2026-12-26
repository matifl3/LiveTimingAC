package ac.livetiming.salas;

import java.time.Duration;
import java.time.Instant;

import ac.livetiming.publicacion.AutoEstado;
import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.publicacion.ResultadoSesion;

/** El resultado de la última sesión de una sala (RB-27). Solo lo toca el hilo escritor (C5). */
class SesionAnterior {

	/** Al cambiar de sesión el juego puede borrar los datos antes de avisar: hasta acá vale lo de antes (RF-21). */
	static final Duration ESPERA_DEL_AVISO = Duration.ofSeconds(10);

	/** La última foto buena de la sesión en curso; null si no hay. */
	private EstadoSala actual;
	/** Desde cuándo faltan datos que {@code actual} tiene; null si no faltan. */
	private Instant bajaDesde;
	/** Null hasta que termina una sesión con vueltas. */
	private ResultadoSesion guardada;
	/** Cuántos resultados se guardaron, para que la página sepa cuándo volver a pedirlo. */
	private int numero;

	/** Recuerda la foto, salvo que a algún piloto se le hayan borrado las vueltas o el tiempo. */
	void enCadaTick(EstadoSala foto, Instant ahora) {
		if (actual != null && seBorroAlgo(foto)) {
			if (bajaDesde == null) {
				bajaDesde = ahora;
			}
			if (Duration.between(bajaDesde, ahora).compareTo(ESPERA_DEL_AVISO) < 0) {
				return;
			}
		}
		bajaDesde = null;
		actual = foto;
	}

	/** La sesión terminó. Sin ninguna vuelta completada se conserva el resultado que había (RF-17). */
	void archivar() {
		if (actual != null && actual.autos().stream().anyMatch(a -> a.vueltas() != null && a.vueltas() > 0)) {
			numero++;
			guardada = ResultadoSesion.de(actual, numero);
		}
		actual = null;
		bajaDesde = null;
	}

	private boolean seBorroAlgo(EstadoSala foto) {
		return actual.autos().stream().anyMatch(antes -> foto.autos().stream()
				.anyMatch(ahora -> ahora.i() == antes.i() && ahora.piloto().equals(antes.piloto()) && perdio(antes, ahora)));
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

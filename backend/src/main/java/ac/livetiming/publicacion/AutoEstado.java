package ac.livetiming.publicacion;

import ac.livetiming.salas.EstadoAuto;

/**
 * Una fila de la tabla en la foto (RC). Los tiempos van en ms; null es sin dato. {@code versionVueltas} cambia
 * cuando cambia el historial del auto. {@code cambioPosicion} son las ganadas (negativo, las perdidas), y junto con
 * {@code paradas}, {@code boxesMs} y {@code vueltasDesdeParada} va null fuera de carrera.
 */
public record AutoEstado(int i, int posicion, String piloto, String auto, Integer vueltas, Integer ultima,
		Integer mejor, Integer gapLider, Integer intervalo, Integer vueltasDoblado, EstadoAuto estado, boolean viejo,
		boolean mejorGlobal, boolean mejorPersonal, Integer ritmo, int versionVueltas, Integer cambioPosicion,
		Integer paradas, Long boxesMs, Integer vueltasDesdeParada, Integer velocidadMaxima, boolean incidente,
		Double spline) {
}

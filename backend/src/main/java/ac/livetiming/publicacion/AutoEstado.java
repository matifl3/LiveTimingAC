package ac.livetiming.publicacion;

import ac.livetiming.salas.EstadoAuto;

/**
 * Una fila de la tabla en la foto (RC). Los tiempos van en ms; null es sin dato. {@code versionVueltas} cambia
 * cuando cambia el historial del auto.
 */
public record AutoEstado(int i, int posicion, String piloto, String auto, Integer vueltas, Integer ultima,
		Integer mejor, Integer gapLider, Integer intervalo, Integer vueltasDoblado, EstadoAuto estado, boolean viejo,
		boolean mejorGlobal, boolean mejorPersonal, Integer ritmo, int versionVueltas) {
}

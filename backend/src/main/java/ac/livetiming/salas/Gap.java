package ac.livetiming.salas;

/**
 * Distancia de una fila al líder y a la de adelante (RB-14). Los tiempos van en ms; null es sin dato o, en
 * {@code vueltasDoblado}, que no está doblado.
 */
record Gap(Integer gapLider, Integer intervalo, Integer vueltasDoblado) {
}

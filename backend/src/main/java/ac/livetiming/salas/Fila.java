package ac.livetiming.salas;

/** Una fila de la clasificacion. Referencia a un auto mutable: solo se usa en el hilo escritor (C5). */
record Fila(Auto auto, int posicion, String piloto, EstadoAuto estado) {
}

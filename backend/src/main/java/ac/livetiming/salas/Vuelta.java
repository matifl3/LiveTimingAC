package ac.livetiming.salas;

/** Una vuelta del historial (RB-13). {@code boxes}: el auto se informó en boxes mientras la recorría. */
record Vuelta(int numero, Integer tiempo, long ts, boolean boxes) {
}

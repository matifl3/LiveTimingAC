package ac.livetiming.salas;

/** Paso de un auto por un borde de mini-sector: en qué vuelta y en qué {@code ts} de la app (RB-14). */
record Cruce(int vuelta, long instante) {
}

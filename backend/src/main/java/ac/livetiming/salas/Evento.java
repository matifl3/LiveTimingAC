package ac.livetiming.salas;

/** Lo que entra en la única cola del hilo escritor (RB-03, D13). */
public sealed interface Evento permits PaqueteRecibido, Tick {
}

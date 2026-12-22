package ac.livetiming.salas;

import java.net.InetSocketAddress;

import ac.livetiming.recepcion.Paquete;

/** Un paquete ya validado, con la dirección de la que llegó (RB-19; el puerto lo usa el ack). */
public record PaqueteRecibido(Paquete paquete, InetSocketAddress origen) implements Evento {
}

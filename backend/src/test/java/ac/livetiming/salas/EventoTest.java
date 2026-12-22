package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.util.List;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteTiming;

/** T-22: los eventos de la cola del hilo escritor (RB-03, C3). */
class EventoTest {

	private static final Paquete PAQUETE = new PaqueteTiming("0123456789abcdef0123456789abcdef", "e1e48c61", 8,
			null, null, 2453, List.of());
	private static final InetSocketAddress ORIGEN = InetSocketAddress.createUnresolved("203.0.113.7", 50000);

	@Test
	void elSwitchSobreEventoNoNecesitaDefault() {
		assertThat(describir(new PaqueteRecibido(PAQUETE, ORIGEN))).isEqualTo("paquete");
		assertThat(describir(new Tick())).isEqualTo("tick");
	}

	@Test
	void paqueteRecibidoLlevaElPaqueteYLaDireccionDeOrigen() {
		PaqueteRecibido recibido = new PaqueteRecibido(PAQUETE, ORIGEN);

		assertThat(recibido.paquete()).isSameAs(PAQUETE);
		assertThat(recibido.origen()).isEqualTo(ORIGEN);
	}

	/** Si se agrega un evento y no se trata acá, esto deja de compilar. */
	private static String describir(Evento evento) {
		return switch (evento) {
			case PaqueteRecibido p -> "paquete";
			case Tick t -> "tick";
		};
	}
}

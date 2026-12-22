package ac.livetiming.soporte;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Reloj de pruebas: el tiempo no corre solo, solo avanza cuando el test llama a
 * {@link #avanzar(Duration)}. Siempre trabaja en UTC.
 */
public class RelojFalso extends Clock {

	private Instant instante;

	public RelojFalso(Instant inicio) {
		this.instante = inicio;
	}

	public void avanzar(Duration duracion) {
		instante = instante.plus(duracion);
	}

	@Override
	public Instant instant() {
		return instante;
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zona) {
		return this;
	}
}

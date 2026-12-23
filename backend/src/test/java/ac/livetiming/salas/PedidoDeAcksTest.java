package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;
import ac.livetiming.recepcion.Paquete;
import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;

/** El ack se pide solo para un paquete aceptado (RB-02). */
class PedidoDeAcksTest {

	private static final String CLAVE = "0123456789abcdeffedcba9876543210";
	private static final InetSocketAddress ORIGEN = new InetSocketAddress("203.0.113.7", 50000);

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final RegistroSalas registro = new RegistroSalas(contadores, reloj);
	private final List<Long> pedidos = new ArrayList<>();
	private final ProcesadorPaquetes procesador = new ProcesadorPaquetes(contadores,
			evento -> evento instanceof PaqueteRecibido recibido && registro.aplicar(recibido),
			recibido -> pedidos.add(recibido.paquete().seq()));

	@Test
	void respondeAckSoloAPaquetesAceptados() {
		aplicar(timing(CLAVE, 1));
		assertThat(pedidos).as("timing de una clave desconocida").isEmpty();

		aplicar(sesion(CLAVE, 2, 2));
		aplicar(sesion(CLAVE, 2, 2));
		aplicar(timing(CLAVE, 3));
		procesador.procesar(new Tick());

		assertThat(pedidos).containsExactly(2L, 3L);
	}

	@Test
	void noRespondeAckSiRechazaPorLimite() {
		for (int n = 1; n <= 6; n++) {
			aplicar(sesion("%016x".formatted(n) + "0".repeat(16), n, 2));
		}

		assertThat(pedidos).containsExactly(1L, 2L, 3L, 4L, 5L);
	}

	@Test
	void noRespondeAckAlTipoNoSoportado() {
		aplicar(sesion(CLAVE, 1, 3));
		aplicar(sesion(CLAVE, 2, 2));
		aplicar(sesion(CLAVE, 3, 6));
		aplicar(timing(CLAVE, 4));

		assertThat(pedidos).containsExactly(2L);
	}

	private void aplicar(Paquete paquete) {
		procesador.procesar(new PaqueteRecibido(paquete, ORIGEN));
	}

	private static PaqueteSesion sesion(String clave, long seq, int tipo) {
		return new PaqueteSesion(clave, "aaaaaaaa", seq, null, null, "monza", "", tipo, "",
				List.of(new AutoSesion(0, "Ana", "tcr", "")));
	}

	private static PaqueteTiming timing(String clave, long seq) {
		return new PaqueteTiming(clave, "aaaaaaaa", seq, null, null, seq,
				List.of(new AutoTiming(0, 1, 1, 0, 0.5, 0.0, 0.0, 100.0, 1000, 0, 0, false, true)));
	}
}

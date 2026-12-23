package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;

/** T-25: creación de salas (RF-1, RB-03, RB-04). */
@ExtendWith(OutputCaptureExtension.class)
class RegistroSalasTest {

	private static final String CLAVE = "0123456789abcdeffedcba9876543210";

	private static final String IP = "203.0.113.7";
	private static final InetSocketAddress ORIGEN = new InetSocketAddress(IP, 50000);

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final RegistroSalas registro = new RegistroSalas(contadores, reloj);

	@Test
	void creaSalaSoloConSesionDeClaveNueva() {
		Sala sala = registro.salaPara(sesion(1), IP).orElseThrow();

		assertThat(sala.clave()).isEqualTo(CLAVE);
		assertThat(sala.codigo()).as("los primeros 16 caracteres de la clave").isEqualTo("0123456789abcdef");
		assertThat(registro.cantidad()).isEqualTo(1);

		assertThat(registro.salaPara(sesion(2), IP)).as("un sesion de una clave conocida no crea otra").containsSame(sala);
		assertThat(registro.salaPara(timing(), IP)).as("un timing de una clave conocida va a su sala").containsSame(sala);
		assertThat(registro.cantidad()).isEqualTo(1);
		assertThat(contadores.valor(ContadoresDiagnostico.SALA_DESCONOCIDA)).isZero();
	}

	@Test
	void ignoraTimingDeClaveDesconocida() {
		assertThat(registro.salaPara(timing(), IP)).isEmpty();

		assertThat(registro.cantidad()).isZero();
		assertThat(contadores.valor(ContadoresDiagnostico.SALA_DESCONOCIDA)).isEqualTo(1);
		assertThat(contadores.resumen()).contains("sala_desconocida=1");
	}

	// ---------- T-26 ----------

	@Test
	void indexaPorClaveYPorCodigo() {
		Sala sala = registro.salaPara(sesion(1), IP).orElseThrow();

		assertThat(registro.porClave(CLAVE)).containsSame(sala);
		assertThat(registro.porCodigo("0123456789abcdef")).containsSame(sala);
		assertThat(registro.porCodigo("ffffffffffffffff")).isEmpty();
	}

	@Test
	void claveCompletaNoApareceEnElLog(CapturedOutput salida) {
		registro.salaPara(sesion(1), IP);

		assertThat(salida.getAll()).contains("Sala creada: 0123456789abcdef").doesNotContain(CLAVE)
				.doesNotContain("fedcba9876543210");
	}

	@Test
	void anotaEnElLogLaSalaVencidaQueBorraUnPaquete(CapturedOutput salida) {
		registro.salaPara(sesion(1), IP);
		reloj.avanzar(Duration.ofMinutes(10));

		registro.salaPara(sesion(2), IP);

		assertThat(salida.getAll()).contains("Sala borrada por inactividad: 0123456789abcdef");
	}

	// ---------- T-27 ----------

	@Test
	void rechazaSalaNumeroDoscientosUno() {
		for (int n = 1; n <= 200; n++) {
			assertThat(registro.salaPara(sesionDe(clave(n)), "10.0.0." + n)).as("sala %d", n).isPresent();
		}

		assertThat(registro.salaPara(sesionDe(clave(201)), IP)).isEmpty();
		assertThat(registro.cantidad()).isEqualTo(200);
		assertThat(contadores.valor(ContadoresDiagnostico.SALAS_RECHAZADAS)).isEqualTo(1);
		assertThat(registro.salaPara(sesionDe(clave(1)), IP)).as("las que existen siguen entrando").isPresent();
	}

	// ---------- T-28 ----------

	@Test
	void rechazaSalaSextaDeLaMismaIp() {
		for (int n = 1; n <= 5; n++) {
			assertThat(registro.salaPara(sesionDe(clave(n)), IP)).as("sala %d", n).isPresent();
		}

		assertThat(registro.salaPara(sesionDe(clave(6)), IP)).as("cuentan todas las que existen").isEmpty();
		assertThat(contadores.valor(ContadoresDiagnostico.SALAS_RECHAZADAS)).isEqualTo(1);
		assertThat(registro.salaPara(sesionDe(clave(6)), "198.51.100.1")).as("otra IP sí puede").isPresent();
	}

	// ---------- T-29 ----------

	@Test
	void rechazaClaveNuevaConCodigoExistente() {
		Sala primera = registro.salaPara(sesion(1), IP).orElseThrow();
		String mismaMitad = "0123456789abcdef" + "0".repeat(16);

		assertThat(registro.salaPara(sesionDe(mismaMitad), IP)).isEmpty();

		assertThat(registro.porCodigo("0123456789abcdef")).containsSame(primera);
		assertThat(registro.cantidad()).isEqualTo(1);
		assertThat(contadores.valor(ContadoresDiagnostico.CODIGO_DUPLICADO)).isEqualTo(1);
	}

	// ---------- T-30 ----------

	@Test
	void cierraLaSalaALas12Horas() {
		Sala primera = registro.salaPara(sesion(1), IP).orElseThrow();

		// Con un paquete cada 9 minutos no vence por inactividad (RB-17).
		for (int n = 1; n <= 79; n++) {
			reloj.avanzar(Duration.ofMinutes(9));
			registro.aplicar(new PaqueteRecibido(sesion(n + 1), ORIGEN));
		}
		reloj.avanzar(Duration.ofMinutes(9).minusMillis(1));
		assertThat(registro.salaPara(timing(), IP)).containsSame(primera);

		reloj.avanzar(Duration.ofMillis(1));
		assertThat(registro.salaPara(timing(), IP)).as("vencida: el timing es de una clave desconocida").isEmpty();
		assertThat(registro.cantidad()).isZero();
		assertThat(registro.porCodigo("0123456789abcdef")).isEmpty();
		assertThat(contadores.valor(ContadoresDiagnostico.SALA_DESCONOCIDA)).isEqualTo(1);

		assertThat(registro.salaPara(sesion(200), IP).orElseThrow()).isNotSameAs(primera);
	}

	// -- fin de los tests --

	private static PaqueteSesion sesion(long seq) {
		return new PaqueteSesion(CLAVE, "e1e48c61", seq, null, null, "monza", "", 2, "", List.of());
	}

	/** Cada n da un código distinto. */
	private static String clave(int n) {
		return "%016x".formatted(n) + "0".repeat(16);
	}

	private static PaqueteSesion sesionDe(String clave) {
		return new PaqueteSesion(clave, "e1e48c61", 1, null, null, "monza", "", 2, "", List.of());
	}

	private static PaqueteTiming timing() {
		return new PaqueteTiming(CLAVE, "e1e48c61", 8, null, null, 1000, List.of());
	}
}

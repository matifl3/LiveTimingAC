package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;

/** T-25: creación de salas (RF-1, RB-03, RB-04). */
@ExtendWith(OutputCaptureExtension.class)
class RegistroSalasTest {

	private static final String CLAVE = "0123456789abcdeffedcba9876543210";

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final RegistroSalas registro = new RegistroSalas(contadores);

	@Test
	void creaSalaSoloConSesionDeClaveNueva() {
		Sala sala = registro.salaPara(sesion(1)).orElseThrow();

		assertThat(sala.clave()).isEqualTo(CLAVE);
		assertThat(sala.codigo()).as("los primeros 16 caracteres de la clave").isEqualTo("0123456789abcdef");
		assertThat(registro.cantidad()).isEqualTo(1);

		assertThat(registro.salaPara(sesion(2))).as("un sesion de una clave conocida no crea otra").containsSame(sala);
		assertThat(registro.salaPara(timing())).as("un timing de una clave conocida va a su sala").containsSame(sala);
		assertThat(registro.cantidad()).isEqualTo(1);
		assertThat(contadores.valor(ContadoresDiagnostico.SALA_DESCONOCIDA)).isZero();
	}

	@Test
	void ignoraTimingDeClaveDesconocida() {
		assertThat(registro.salaPara(timing())).isEmpty();

		assertThat(registro.cantidad()).isZero();
		assertThat(contadores.valor(ContadoresDiagnostico.SALA_DESCONOCIDA)).isEqualTo(1);
		assertThat(contadores.resumen()).contains("sala_desconocida=1");
	}

	// ---------- T-26 ----------

	@Test
	void indexaPorClaveYPorCodigo() {
		Sala sala = registro.salaPara(sesion(1)).orElseThrow();

		assertThat(registro.porClave(CLAVE)).containsSame(sala);
		assertThat(registro.porCodigo("0123456789abcdef")).containsSame(sala);
		assertThat(registro.porCodigo("ffffffffffffffff")).isEmpty();
	}

	@Test
	void claveCompletaNoApareceEnElLog(CapturedOutput salida) {
		registro.salaPara(sesion(1));

		assertThat(salida.getAll()).contains("Sala creada: 0123456789abcdef").doesNotContain(CLAVE)
				.doesNotContain("fedcba9876543210");
	}

	// ---------- T-27 ----------

	@Test
	void rechazaSalaNumeroDoscientosUno() {
		for (int n = 1; n <= 200; n++) {
			assertThat(registro.salaPara(sesionDe(clave(n)))).as("sala %d", n).isPresent();
		}

		assertThat(registro.salaPara(sesionDe(clave(201)))).isEmpty();
		assertThat(registro.cantidad()).isEqualTo(200);
		assertThat(contadores.valor(ContadoresDiagnostico.SALAS_RECHAZADAS)).isEqualTo(1);
		assertThat(registro.salaPara(sesionDe(clave(1)))).as("las que existen siguen entrando").isPresent();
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

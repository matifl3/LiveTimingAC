package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.PaqueteSesion;
import ac.livetiming.recepcion.PaqueteTiming;
import ac.livetiming.soporte.ContadoresDiagnostico;

/** T-25: creación de salas (RF-1, RB-03, RB-04). */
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

	private static PaqueteSesion sesion(long seq) {
		return new PaqueteSesion(CLAVE, "e1e48c61", seq, null, null, "monza", "", 2, "", List.of());
	}

	private static PaqueteTiming timing() {
		return new PaqueteTiming(CLAVE, "e1e48c61", 8, null, null, 1000, List.of());
	}
}

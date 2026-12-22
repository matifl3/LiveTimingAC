package ac.livetiming.recepcion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import ac.livetiming.salas.ProcesadorPaquetes;

/** T-20 y C11: dentro de Spring, el receptor arranca, pero los tests nunca abren el puerto 9600. */
@SpringBootTest
class ReceptorUdpContextoTest {

	@Autowired
	private ReceptorUdp receptor;

	@Autowired
	private ProcesadorPaquetes procesador;

	@Test
	void elHiloEscritorArrancaConElBackend() {
		assertThat(procesador.isRunning()).isTrue();
	}

	@Test
	void ningunTestAbreElPuerto9600() {
		assertThat(receptor.isRunning()).isTrue();
		assertThat(receptor.puertoLocal()).isPositive().isNotEqualTo(ReceptorUdp.PUERTO_POR_DEFECTO);
	}
}

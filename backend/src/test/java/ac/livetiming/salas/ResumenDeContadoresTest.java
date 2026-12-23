package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import ac.livetiming.publicacion.PublicadorEstado;
import ac.livetiming.recepcion.EmisorAcks;
import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;

/** El resumen de contadores sale cada 60 s desde el Tick (RNF-8). */
@ExtendWith(OutputCaptureExtension.class)
class ResumenDeContadoresTest {

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final ProcesadorPaquetes procesador = new ProcesadorPaquetes(contadores,
			new RegistroSalas(contadores, reloj), new PublicadorEstado((codigo, mensaje) -> {
			}, reloj, contadores), new EmisorAcks(contadores, reloj));

	@Test
	void escribeElResumenCada60Segundos(CapturedOutput salida) {
		tickTras(0);
		tickTras(59_999);
		assertThat(lineas(salida)).isZero();

		contadores.incrementar(ContadoresDiagnostico.RECIBIDOS);
		tickTras(1);
		assertThat(lineas(salida)).isEqualTo(1);
		assertThat(salida.getAll()).contains("INFO", "recibidos=1", "limitados_rest=0");

		tickTras(250);
		tickTras(59_750);
		assertThat(lineas(salida)).as("sin actividad también, y acumulado").isEqualTo(2);
		assertThat(salida.getAll().split("Resumen de contadores")[2]).contains("recibidos=1");

		tickTras(600_000);
		assertThat(lineas(salida)).as("un salto del reloj da una sola línea").isEqualTo(3);
		tickTras(59_999);
		assertThat(lineas(salida)).isEqualTo(3);
	}

	private void tickTras(long ms) {
		reloj.avanzar(Duration.ofMillis(ms));
		procesador.procesar(new Tick());
	}

	private static int lineas(CapturedOutput salida) {
		return salida.getAll().split("Resumen de contadores", -1).length - 1;
	}
}

package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** T-17: contadores atómicos por nombre y un resumen para el log (RNF-8, C7). */
class ContadoresDiagnosticoTest {

	@Test
	void elResumenMuestraLosContadoresIncrementados() {
		ContadoresDiagnostico contadores = new ContadoresDiagnostico();

		contadores.incrementar(ContadoresDiagnostico.RECIBIDOS);
		contadores.incrementar(ContadoresDiagnostico.RECIBIDOS);
		contadores.incrementar(ContadoresDiagnostico.INVALIDOS);

		assertThat(contadores.resumen()).contains("recibidos=2", "invalidos=1");
	}

	@Test
	void unContadorQueNuncaSubioValeCero() {
		ContadoresDiagnostico contadores = new ContadoresDiagnostico();

		assertThat(contadores.valor(ContadoresDiagnostico.LIMITADOS_IP)).isZero();
	}

	@Test
	void elResumenIncluyeTodosLosContadoresAunqueValganCero() {
		String resumen = new ContadoresDiagnostico().resumen();

		assertThat(resumen.split(" ")).containsExactlyInAnyOrder("recibidos=0", "aceptados=0", "invalidos=0",
				"autos_descartados=0", "sala_desconocida=0", "sesion_obsoletos=0", "timing_viejo=0", "timing_cola=0",
				"auto_sin_plantel=0", "limitados_ip=0", "limitados_emisor=0", "salas_rechazadas=0",
				"codigo_duplicado=0", "emisor_duplicado=0", "tipo_no_soportado=0", "rondas_incompletas=0",
				"errores_ack=0", "errores_publicacion=0", "errores_escritor=0", "limitados_rest=0",
				"espectadores_rechazados=0", "suscripciones_rechazadas=0");
	}

	@Test
	void elResumenIncluyeLosContadoresDeEstaRamaAunqueValganCero() {
		String resumen = new ContadoresDiagnostico().resumen();

		assertThat(resumen).contains("recibidos=0", "invalidos=0", "autos_descartados=0", "limitados_ip=0",
				"limitados_emisor=0");
	}
}

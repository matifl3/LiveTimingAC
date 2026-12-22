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
	void elResumenIncluyeLosContadoresDeEstaRamaAunqueValganCero() {
		String resumen = new ContadoresDiagnostico().resumen();

		assertThat(resumen).contains("recibidos=0", "invalidos=0", "autos_descartados=0", "limitados_ip=0",
				"limitados_emisor=0");
	}
}

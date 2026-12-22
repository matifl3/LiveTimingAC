package ac.livetiming.recepcion;

import static ac.livetiming.recepcion.Datagramas.SESION;
import static ac.livetiming.recepcion.Datagramas.TIMING;
import static ac.livetiming.recepcion.Datagramas.modificar;
import static ac.livetiming.recepcion.Datagramas.modificarAuto;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ac.livetiming.soporte.ContadoresDiagnostico;

/** T-16: lo que no empieza con { o no es JSON válido se descarta; los campos desconocidos se ignoran (RB-01, C7). */
class ParserJsonTest {

	private ContadoresDiagnostico contadores;
	private ParserPaquetes parser;

	@BeforeEach
	void crear() {
		contadores = new ContadoresDiagnostico();
		parser = new ParserPaquetes(contadores);
	}

	@ParameterizedTest(name = "[{index}] {0}")
	@ValueSource(strings = { "", "hola", "null", "[]", "[1,2]", "\"sesion\"", "42" })
	void descartaLoQueNoEmpiezaConLlave(String texto) {
		descartaYCuenta(texto);
	}

	@Test
	void descartaEspaciosOBomAntesDeLaLlave() {
		descartaYCuenta(" " + SESION);
		descartaYCuenta("\n" + SESION);
		descartaYCuenta("﻿" + SESION);
	}

	@Test
	void descartaJsonConBasuraOClavesRepetidas() {
		descartaYCuenta(SESION + "x");
		descartaYCuenta(SESION + "{}");
		descartaYCuenta(SESION + " ]");
		descartaYCuenta(SESION.replaceFirst("\"seq\":7", "\"seq\":7,\"seq\":8"));
		descartaYCuenta(TIMING.replaceFirst("\"pos\":1", "\"pos\":1,\"pos\":2"));
		descartaYCuenta(SESION.substring(0, SESION.length() - 5));
		descartaYCuenta("{");
		descartaYCuenta("{'t':'sesion'}");
	}

	@Test
	void ignoraCamposDesconocidos() {
		String conPin = modificar(SESION, r -> r.put("pin", "123456").put("version", 2));
		String autoConExtra = modificarAuto(TIMING, a -> a.put("sector", 3));

		assertThat(parser.parsear(conPin)).isPresent();
		assertThat(parser.parsear(autoConExtra)).get().isInstanceOfSatisfying(PaqueteTiming.class,
				t -> assertThat(t.autos()).hasSize(2));
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isZero();
		assertThat(contadores.valor(ContadoresDiagnostico.AUTOS_DESCARTADOS)).isZero();
	}

	private void descartaYCuenta(String texto) {
		long antes = contadores.valor(ContadoresDiagnostico.INVALIDOS);

		assertThat(parser.parsear(texto)).as(texto).isEmpty();
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).as(texto).isEqualTo(antes + 1);
	}
}

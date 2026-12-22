package ac.livetiming.recepcion;

import static ac.livetiming.recepcion.Datagramas.SESION;
import static ac.livetiming.recepcion.Datagramas.TIMING;
import static ac.livetiming.recepcion.Datagramas.modificar;
import static ac.livetiming.recepcion.Datagramas.modificarAuto;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import ac.livetiming.soporte.ContadoresDiagnostico;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** T-15: validación de cada auto según «Validación en el backend» (PU, RNF-9, C7). */
class ParserAutosTest {

	private ContadoresDiagnostico contadores;
	private ParserPaquetes parser;

	@BeforeEach
	void crear() {
		contadores = new ContadoresDiagnostico();
		parser = new ParserPaquetes(contadores);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("autosInvalidos")
	void descartaAutoFueraDeRangoSinTirarElPaquete(String caso, String base, Consumer<ObjectNode> cambio) {
		Paquete paquete = parser.parsear(modificarAuto(base, cambio)).orElseThrow();

		assertThat(ids(paquete)).as("se descarta solo el auto 0; el auto 1 se conserva").containsExactly(1);
		assertThat(contadores.valor(ContadoresDiagnostico.AUTOS_DESCARTADOS)).isEqualTo(1);
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isZero();
	}

	static Stream<Arguments> autosInvalidos() {
		return Stream.of(
				caso("sin i", TIMING, a -> a.remove("i")),
				caso("i null", TIMING, a -> a.putNull("i")),
				caso("i negativo", TIMING, a -> a.put("i", -1)),
				caso("i 64", TIMING, a -> a.put("i", 64)),
				caso("i como texto", TIMING, a -> a.put("i", "0")),
				caso("i sin i en sesion", SESION, a -> a.remove("i")),
				caso("pos negativa", TIMING, a -> a.put("pos", -1)),
				caso("posVivo negativa", TIMING, a -> a.put("posVivo", -1)),
				caso("vueltas negativas", TIMING, a -> a.put("vueltas", -1)),
				caso("actual negativo", TIMING, a -> a.put("actual", -1)),
				caso("ultima negativa", TIMING, a -> a.put("ultima", -1)),
				caso("mejor negativa", TIMING, a -> a.put("mejor", -1)),
				caso("mejor mayor que un int", TIMING, a -> a.put("mejor", 2_147_483_648L)),
				caso("spline negativo", TIMING, a -> a.put("spline", -0.01)),
				caso("spline mayor que 1", TIMING, a -> a.put("spline", 1.01)),
				caso("spline como texto", TIMING, a -> a.put("spline", "0.5")),
				caso("vel negativa", TIMING, a -> a.put("vel", -0.1)),
				caso("x como texto", TIMING, a -> a.put("x", "a")),
				caso("z booleano", TIMING, a -> a.put("z", true)),
				caso("boxes como texto", TIMING, a -> a.put("boxes", "false")),
				caso("conectado numérico", TIMING, a -> a.put("conectado", 1)),
				caso("piloto de 65 caracteres", SESION, a -> a.put("piloto", "a".repeat(65))),
				caso("piloto numérico", SESION, a -> a.put("piloto", 7)),
				caso("auto de 65 caracteres", SESION, a -> a.put("auto", "a".repeat(65))),
				caso("equipo booleano", SESION, a -> a.put("equipo", false)));
	}

	@Test
	void descartaUnAutoQueNoEsUnObjeto() {
		Paquete paquete = parser.parsear(modificar(TIMING, r -> ((ArrayNode) r.get("autos")).set(0, 5))).orElseThrow();

		assertThat(ids(paquete)).containsExactly(1);
		assertThat(contadores.valor(ContadoresDiagnostico.AUTOS_DESCARTADOS)).isEqualTo(1);
	}

	@Test
	void aceptaLosExtremosDeCadaRango() {
		String texto = modificarAuto(TIMING, a -> a.put("i", 63).put("spline", 1.0).put("pos", 0).put("posVivo", 0)
				.put("vueltas", 0).put("vel", 0).put("actual", 0).put("x", -1.0e9).put("z", 1.0e9));

		AutoTiming auto = ((PaqueteTiming) parser.parsear(texto).orElseThrow()).autos().getFirst();

		assertThat(auto.i()).isEqualTo(63);
		assertThat(auto.spline()).isEqualTo(1.0);
		assertThat(contadores.valor(ContadoresDiagnostico.AUTOS_DESCARTADOS)).isZero();
	}

	@Test
	void exigeEnterosSinDecimales() {
		descartaUnAuto(modificarAuto(TIMING, a -> a.put("vueltas", 3.0)));
		descartaUnAuto(TIMING.replaceFirst("\"vueltas\":3", "\"vueltas\":3e0"));
		descartaUnAuto(modificarAuto(TIMING, a -> a.put("ultima", 91234.5)));
		descartaUnAuto(modificarAuto(SESION, a -> a.put("i", 0.0)));
	}

	@Test
	void descartaIRepetidoConservandoElPrimero() {
		String texto = modificar(TIMING, r -> ((ObjectNode) r.get("autos").get(1)).put("i", 0));

		PaqueteTiming timing = (PaqueteTiming) parser.parsear(texto).orElseThrow();

		assertThat(timing.autos()).singleElement().satisfies(a -> {
			assertThat(a.i()).isZero();
			assertThat(a.pos()).as("es el primero").isEqualTo(1);
		});
		assertThat(contadores.valor(ContadoresDiagnostico.AUTOS_DESCARTADOS)).isEqualTo(1);
	}

	@Test
	void descartaPaqueteSiSeDescartanTodosLosAutos() {
		String texto = modificar(SESION, r -> {
			((ObjectNode) r.get("autos").get(0)).put("i", 99);
			((ObjectNode) r.get("autos").get(1)).put("i", -5);
		});

		assertThat(parser.parsear(texto)).isEmpty();
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isEqualTo(1);
	}

	@Test
	void aceptaAutosVacio() {
		Paquete sesion = parser.parsear(modificar(SESION, r -> r.set("autos", r.arrayNode()))).orElseThrow();
		Paquete timing = parser.parsear(modificar(TIMING, r -> r.set("autos", r.arrayNode()))).orElseThrow();

		assertThat(ids(sesion)).isEmpty();
		assertThat(ids(timing)).isEmpty();
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isZero();
	}

	@Test
	void cuentaLosCaracteresDespuesDeDecodificar() {
		String eAcentuada = "\\u00e9";
		String emoji = "\\ud83c\\udfce";
		String con64 = SESION.replace("\"piloto\":\"Ana\"", "\"piloto\":\"" + eAcentuada.repeat(64) + "\"");
		String con65 = SESION.replace("\"piloto\":\"Ana\"", "\"piloto\":\"" + eAcentuada.repeat(65) + "\"");
		String emojis64 = SESION.replace("\"piloto\":\"Ana\"", "\"piloto\":\"" + emoji.repeat(64) + "\"");

		PaqueteSesion sesion = (PaqueteSesion) parser.parsear(con64).orElseThrow();
		assertThat(sesion.autos().getFirst().piloto()).isEqualTo("é".repeat(64));
		assertThat(ids(parser.parsear(emojis64).orElseThrow())).as("un emoji es un solo carácter").containsExactly(0, 1);
		descartaUnAuto(con65);
	}

	@Test
	void cuentaAutosDescartados() {
		parser.parsear(modificarAuto(TIMING, a -> a.put("spline", 2.0)));
		parser.parsear(modificarAuto(SESION, a -> a.put("i", 64)));

		assertThat(contadores.valor(ContadoresDiagnostico.AUTOS_DESCARTADOS)).isEqualTo(2);
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isZero();
	}

	private void descartaUnAuto(String texto) {
		long antes = contadores.valor(ContadoresDiagnostico.AUTOS_DESCARTADOS);

		assertThat(ids(parser.parsear(texto).orElseThrow())).hasSize(1);
		assertThat(contadores.valor(ContadoresDiagnostico.AUTOS_DESCARTADOS)).isEqualTo(antes + 1);
	}

	private static java.util.List<Integer> ids(Paquete paquete) {
		return switch (paquete) {
			case PaqueteSesion s -> s.autos().stream().map(AutoSesion::i).toList();
			case PaqueteTiming t -> t.autos().stream().map(AutoTiming::i).toList();
		};
	}

	private static Arguments caso(String nombre, String base, Consumer<ObjectNode> cambio) {
		return Arguments.of(nombre, base, cambio);
	}
}

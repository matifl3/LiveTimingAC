package ac.livetiming.recepcion;

import static ac.livetiming.recepcion.Datagramas.SESION;
import static ac.livetiming.recepcion.Datagramas.TIMING;
import static ac.livetiming.recepcion.Datagramas.modificar;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import ac.livetiming.soporte.ContadoresDiagnostico;
import tools.jackson.databind.node.ObjectNode;

/** T-14: validación de la cabecera según «Validación en el backend» (RB-01, PU, C7). */
class ParserCabeceraTest {

	private ContadoresDiagnostico contadores;
	private ParserPaquetes parser;

	@BeforeEach
	void crear() {
		contadores = new ContadoresDiagnostico();
		parser = new ParserPaquetes(contadores);
	}

	@Test
	void losDatagramasBaseSonValidos() {
		assertThat(parser.parsear(SESION)).isPresent();
		assertThat(parser.parsear(TIMING)).isPresent();
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isZero();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("cabecerasInvalidas")
	void exigeTSalaEmisorYSeq(String caso, Consumer<ObjectNode> cambio) {
		descartaYCuenta(SESION, cambio);
		descartaYCuenta(TIMING, cambio);
	}

	static Stream<Arguments> cabecerasInvalidas() {
		return Stream.of(
				caso("sin t", r -> r.remove("t")),
				caso("sin sala", r -> r.remove("sala")),
				caso("sala de 31 caracteres", r -> r.put("sala", "0123456789abcdef0123456789abcde")),
				caso("sala de 33 caracteres", r -> r.put("sala", "0123456789abcdef0123456789abcdef0")),
				caso("sala en mayúscula", r -> r.put("sala", "0123456789ABCDEF0123456789ABCDEF")),
				caso("sala no hexadecimal", r -> r.put("sala", "0123456789abcdef0123456789abcdeg")),
				caso("sala numérica", r -> r.put("sala", 12345)),
				caso("sala null", r -> r.putNull("sala")),
				caso("sin emisor", r -> r.remove("emisor")),
				caso("emisor de 7 caracteres", r -> r.put("emisor", "e1e48c6")),
				caso("emisor de 9 caracteres", r -> r.put("emisor", "e1e48c611")),
				caso("emisor en mayúscula", r -> r.put("emisor", "E1E48C61")),
				caso("emisor no hexadecimal", r -> r.put("emisor", "e1e48c6z")),
				caso("sin seq", r -> r.remove("seq")),
				caso("seq 0", r -> r.put("seq", 0)),
				caso("seq negativo", r -> r.put("seq", -1)),
				caso("seq con decimales", r -> r.put("seq", 7.0)),
				caso("seq como texto", r -> r.put("seq", "7")),
				caso("seq mayor que un long", r -> r.put("seq", new BigInteger("9223372036854775808"))));
	}

	@Test
	void aceptaSeqHastaElMaximoDeUnLong() {
		assertThat(parser.parsear(modificar(SESION, r -> r.put("seq", Long.MAX_VALUE)))).isPresent();
	}

	@ParameterizedTest(name = "t = {0}")
	@MethodSource("tiposInvalidos")
	void rechazaTAckODesconocido(String caso, Consumer<ObjectNode> cambio) {
		descartaYCuenta(SESION, cambio);
	}

	static Stream<Arguments> tiposInvalidos() {
		return Stream.of(
				caso("ack", r -> r.put("t", "ack")),
				caso("desconocido", r -> r.put("t", "pin")),
				caso("en mayúscula", r -> r.put("t", "SESION")),
				caso("numérico", r -> r.put("t", 1)),
				caso("null", r -> r.putNull("t")));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("partesInvalidas")
	void validaParteYPartes(String caso, Consumer<ObjectNode> cambio) {
		descartaYCuenta(SESION, cambio);
		descartaYCuenta(TIMING, cambio);
	}

	static Stream<Arguments> partesInvalidas() {
		return Stream.of(
				caso("parte sin partes", r -> r.put("parte", 0)),
				caso("partes sin parte", r -> r.put("partes", 2)),
				caso("partes 1", r -> r.put("parte", 0).put("partes", 1)),
				caso("partes 65", r -> r.put("parte", 0).put("partes", 65)),
				caso("parte igual a partes", r -> r.put("parte", 2).put("partes", 2)),
				caso("parte negativa", r -> r.put("parte", -1).put("partes", 2)),
				caso("parte como texto", r -> r.put("parte", "0").put("partes", 2)),
				caso("partes null", r -> r.put("parte", 0).putNull("partes")));
	}

	@Test
	void aceptaPartesValidas() {
		PaqueteTiming timing = (PaqueteTiming) parser
				.parsear(modificar(TIMING, r -> r.put("parte", 63).put("partes", 64))).orElseThrow();

		assertThat(timing.parte()).isEqualTo(63);
		assertThat(timing.partes()).isEqualTo(64);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("camposDeSesionInvalidos")
	void exigeCamposDeCabeceraDeSesionYTiming(String caso, String base, Consumer<ObjectNode> cambio) {
		descartaYCuenta(base, cambio);
	}

	static Stream<Arguments> camposDeSesionInvalidos() {
		return Stream.of(
				Arguments.of("sesion sin pista", SESION, cambio(r -> r.remove("pista"))),
				Arguments.of("sesion sin layout", SESION, cambio(r -> r.remove("layout"))),
				Arguments.of("sesion sin servidor", SESION, cambio(r -> r.remove("servidor"))),
				Arguments.of("sesion con pista numérica", SESION, cambio(r -> r.put("pista", 3))),
				Arguments.of("sesion sin tipo", SESION, cambio(r -> r.remove("tipo"))),
				Arguments.of("sesion con tipo null", SESION, cambio(r -> r.putNull("tipo"))),
				Arguments.of("sesion con tipo con decimales", SESION, cambio(r -> r.put("tipo", 2.0))),
				Arguments.of("sesion con tipo como texto", SESION, cambio(r -> r.put("tipo", "2"))),
				Arguments.of("sesion sin autos", SESION, cambio(r -> r.remove("autos"))),
				Arguments.of("sesion con autos que no es arreglo", SESION, cambio(r -> r.put("autos", "x"))),
				Arguments.of("timing sin ts", TIMING, cambio(r -> r.remove("ts"))),
				Arguments.of("timing con ts negativo", TIMING, cambio(r -> r.put("ts", -1))),
				Arguments.of("timing con ts con decimales", TIMING, cambio(r -> r.put("ts", 2453.5))),
				Arguments.of("timing sin autos", TIMING, cambio(r -> r.remove("autos"))),
				Arguments.of("timing con autos null", TIMING, cambio(r -> r.putNull("autos"))));
	}

	@Test
	void aceptaTextosDeCabeceraNullYTipoFueraDeRango() {
		PaqueteSesion sesion = (PaqueteSesion) parser
				.parsear(modificar(SESION, r -> r.putNull("pista").putNull("layout").putNull("servidor").put("tipo", 9)))
				.orElseThrow();

		assertThat(sesion.pista()).isNull();
		assertThat(sesion.tipo()).as("el rango de tipo lo controla la rama 3").isEqualTo(9);
	}

	@Test
	void descartaTextoDeCabeceraDeMasDe64() {
		String sesenta_y_cuatro = "a".repeat(64);

		assertThat(parser.parsear(modificar(SESION, r -> r.put("pista", sesenta_y_cuatro)))).isPresent();
		descartaYCuenta(SESION, r -> r.put("pista", sesenta_y_cuatro + "a"));
		descartaYCuenta(SESION, r -> r.put("layout", sesenta_y_cuatro + "a"));
	}

	@Test
	void elNombreDelServidorAdmiteHasta256() {
		String deLfm = "lowfuelmotorsport.com | TCR Cup | DRY Practice 1 EU | S24W11 #LFMPREU";

		assertThat(parser.parsear(modificar(SESION, r -> r.put("servidor", deLfm)))).isPresent();
		assertThat(parser.parsear(modificar(SESION, r -> r.put("servidor", "a".repeat(256))))).isPresent();
		descartaYCuenta(SESION, r -> r.put("servidor", "a".repeat(257)));
	}

	private void descartaYCuenta(String base, Consumer<ObjectNode> cambio) {
		long antes = contadores.valor(ContadoresDiagnostico.INVALIDOS);

		assertThat(parser.parsear(modificar(base, cambio))).isEmpty();
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isEqualTo(antes + 1);
	}

	private static Arguments caso(String nombre, Consumer<ObjectNode> cambio) {
		return Arguments.of(nombre, cambio);
	}

	private static Consumer<ObjectNode> cambio(Consumer<ObjectNode> cambio) {
		return cambio;
	}
}

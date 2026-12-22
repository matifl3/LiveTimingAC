package ac.livetiming.recepcion;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ac.livetiming.soporte.ContadoresDiagnostico;

/** Tests de contrato y de validación del parser (PU, RB-01, C6, C7). */
class ParserPaquetesTest {

	static final String CLAVE = "0123456789abcdef0123456789abcdef";

	private ContadoresDiagnostico contadores;
	private ParserPaquetes parser;

	@BeforeEach
	void crear() {
		contadores = new ContadoresDiagnostico();
		parser = new ParserPaquetes(contadores);
	}

	// ---------- T-12: contrato con los datagramas reales de sesion ----------

	@Test
	void parseaDatagramasRealesDeSesion() throws Exception {
		List<Path> fixtures = fixtures("_sesion_");
		assertThat(fixtures).hasSize(8);

		for (Path fixture : fixtures) {
			String texto = Files.readString(fixture, StandardCharsets.US_ASCII);

			Optional<Paquete> resultado = parser.parsear(texto);

			assertThat(resultado).as(fixture.getFileName().toString()).get().isInstanceOf(PaqueteSesion.class);
			PaqueteSesion sesion = (PaqueteSesion) resultado.get();
			assertThat(sesion.sala()).isEqualTo(CLAVE);
			assertThat(sesion.emisor()).matches("[0-9a-f]{8}");
			assertThat(sesion.seq()).isPositive();
			assertThat(sesion.partes()).isEqualTo(2);
			assertThat(sesion.tipo()).isIn(0, 1, 2);
			assertThat(sesion.pista()).isNotBlank();
			assertThat(sesion.autos()).hasSize(cantidadDeAutos(texto));
			assertThat(sesion.autos()).allSatisfy(a -> assertThat(a.piloto()).isNotBlank());
		}
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isZero();
		assertThat(contadores.valor(ContadoresDiagnostico.AUTOS_DESCARTADOS)).isZero();
	}

	@Test
	void parseaElCambioDeSesionConElPilotoQueEntra() throws Exception {
		PaqueteSesion sesion = (PaqueteSesion) parser.parsear(leer("cambio_sesion_parte1.json")).orElseThrow();

		assertThat(sesion.layout()).isEqualTo("junior");
		assertThat(sesion.parte()).isEqualTo(1);
		assertThat(sesion.autos()).filteredOn(a -> a.i() == 19).singleElement()
				.satisfies(a -> assertThat(a.piloto()).isEqualTo("Piloto Nuevo"));
	}

	// ---------- T-13: contrato con los datagramas reales de timing ----------

	@Test
	void parseaDatagramasRealesDeTiming() throws Exception {
		List<Path> fixtures = fixtures("_timing_");
		assertThat(fixtures).hasSize(16);

		for (Path fixture : fixtures) {
			String texto = Files.readString(fixture, StandardCharsets.US_ASCII);

			Optional<Paquete> resultado = parser.parsear(texto);

			assertThat(resultado).as(fixture.getFileName().toString()).get().isInstanceOf(PaqueteTiming.class);
			PaqueteTiming timing = (PaqueteTiming) resultado.get();
			assertThat(timing.sala()).isEqualTo(CLAVE);
			assertThat(timing.ts()).isPositive();
			assertThat(timing.partes()).isEqualTo(4);
			assertThat(timing.autos()).hasSize(cantidadDeAutos(texto));
			assertThat(timing.autos()).allSatisfy(a -> {
				assertThat(a.spline()).isBetween(0.0, 1.0);
				assertThat(a.posVivo()).isPositive();
				assertThat(a.conectado()).isNotNull();
			});
		}
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isZero();
		assertThat(contadores.valor(ContadoresDiagnostico.AUTOS_DESCARTADOS)).isZero();
	}

	@Test
	void conservaLosTiemposDeLosFixturesDePractica() throws Exception {
		PaqueteTiming timing = (PaqueteTiming) parser.parsear(leer("practica_timing_parte0.json")).orElseThrow();

		assertThat(timing.autos()).anySatisfy(a -> assertThat(a.mejor()).isPositive());
	}

	@Test
	void unCampoNullOAusenteQuedaComoSinDatoYNoComoCero() {
		String texto = """
				{"t":"timing","sala":"%s","emisor":"e1e48c61","seq":5,"ts":1000,"autos":[
				{"i":0,"pos":null,"posVivo":1,"vueltas":0,"spline":0.5,"x":1.0,"z":2.0,"vel":null,"actual":0,
				"ultima":null,"boxes":false,"conectado":true}]}""".formatted(CLAVE);

		AutoTiming auto = ((PaqueteTiming) parser.parsear(texto).orElseThrow()).autos().getFirst();

		assertThat(auto.pos()).isNull();
		assertThat(auto.vel()).isNull();
		assertThat(auto.ultima()).isNull();
		assertThat(auto.mejor()).as("ausente").isNull();
		assertThat(auto.actual()).as("0 es «sin tiempo», un dato distinto de null").isZero();
	}

	// ---------- utilidades ----------

	static List<Path> fixtures(String filtro) throws IOException, URISyntaxException {
		Path carpeta = Path.of(ParserPaquetesTest.class.getResource("/datagramas").toURI());
		try (Stream<Path> archivos = Files.list(carpeta)) {
			return archivos.filter(p -> p.getFileName().toString().contains(filtro)).sorted().toList();
		}
	}

	static String leer(String nombre) throws IOException, URISyntaxException {
		return Files.readString(Path.of(ParserPaquetesTest.class.getResource("/datagramas/" + nombre).toURI()),
				StandardCharsets.US_ASCII);
	}

	/** Cuenta los autos del texto crudo, sin usar el parser: cada auto empieza con {"i":. */
	private static int cantidadDeAutos(String texto) {
		return texto.split("\\{\"i\":", -1).length - 1;
	}
}

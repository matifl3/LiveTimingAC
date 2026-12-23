package ac.livetiming.constitucion;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests que vigilan la constitución (docs/constitucion.md). Cada principio tiene dos tests:
 * uno revisa el proyecto real y otro demuestra que el chequeo detecta la violación.
 * Maven corre los tests con la carpeta {@code backend/} como directorio de trabajo.
 */
class ConstitucionTest {

	private static final Path SRC = Path.of("src");
	private static final Path SRC_MAIN = Path.of("src/main");
	private static final Path SRC_TEST = Path.of("src/test");
	private static final Path SALAS = Path.of("src/main/java/ac/livetiming/salas");
	private static final Path POM = Path.of("pom.xml");

	private static final Pattern PERSISTENCIA = Pattern.compile("@Entity|jakarta\\.persistence|JdbcTemplate");
	private static final Pattern LOCKS = Pattern.compile("\\bsynchronized\\b|Lock");
	private static final Pattern SLEEP_O_INSTANT = Pattern
			.compile("Thread\\.sleep|Instant\\.now\\(\\)|Clock\\.system");
	private static final Pattern INSTANT_NOW = Pattern.compile("Instant\\.now\\(\\)");

	@TempDir
	Path temporal;

	// ---------- C4: todo en memoria, sin persistencia (T-05) ----------

	@Test
	void c4_noHayPersistenciaEnElProyecto() throws IOException {
		assertThat(Escaner.buscar(SRC, PERSISTENCIA, Escaner::esDeConstitucion)).isEmpty();
		assertThat(Files.readString(POM)).doesNotContain("spring-boot-starter-data");
	}

	@Test
	void c4_detectaPersistenciaProhibida() throws IOException {
		Files.writeString(temporal.resolve("Prueba.txt"), "import jakarta.persistence.Entity;\n");

		assertThat(Escaner.buscar(temporal, PERSISTENCIA, p -> false)).hasSize(1);
	}

	// ---------- C5: sin locks en el paquete de salas (T-06) ----------

	@Test
	void c5_elPaqueteSalasNoUsaLocks() {
		assertThat(Escaner.buscar(SALAS, LOCKS, p -> false)).isEmpty();
	}

	@Test
	void c5_detectaSynchronizedYLock() throws IOException {
		Files.writeString(temporal.resolve("A.txt"), "public synchronized void x() {}\n");
		Files.writeString(temporal.resolve("B.txt"), "private final ReentrantLock cerrojo;\n");

		assertThat(Escaner.buscar(temporal, LOCKS, p -> false)).hasSize(2);
	}

	// ---------- C11: tests deterministas, el tiempo sale del Clock (T-07) ----------

	@Test
	void c11_losTestsNoUsanSleepNiElRelojReal() {
		assertThat(Escaner.buscar(SRC_TEST, SLEEP_O_INSTANT, Escaner::esDeConstitucion)).isEmpty();
	}

	@Test
	void c11_elCodigoDeProduccionNoUsaInstantNow() {
		assertThat(Escaner.buscar(SRC_MAIN, INSTANT_NOW, p -> false)).isEmpty();
	}

	@Test
	void c11_detectaSleepEInstantNow() throws IOException {
		Files.writeString(temporal.resolve("A.txt"), "Thread.sleep(1);\n");
		Files.writeString(temporal.resolve("B.txt"), "var ahora = Instant.now();\n");

		assertThat(Escaner.buscar(temporal, SLEEP_O_INSTANT, p -> false)).hasSize(2);
	}

	// ---------- C1: stack cerrado (T-08) ----------

	@Test
	void c1_soloHayDependenciasPermitidas() {
		assertThat(Escaner.dependencias(POM)).isNotEmpty();
		assertThat(Escaner.noPermitidas(POM)).isEmpty();
	}

	@Test
	void c2_elPomNoTieneModules() {
		assertThat(Escaner.tieneModules(POM)).isFalse();
	}

	@Test
	void c1_detectaUnaDependenciaProhibida() throws IOException {
		Path pom = temporal.resolve("pom.xml");
		Files.writeString(pom, """
				<project>
				  <dependencies>
				    <dependency><artifactId>spring-boot-starter-webmvc</artifactId></dependency>
				    <dependency><artifactId>spring-boot-starter-actuator</artifactId></dependency>
				  </dependencies>
				</project>
				""");

		assertThat(Escaner.noPermitidas(pom)).containsExactly("spring-boot-starter-actuator");
	}

	@Test
	void c2_detectaModules() throws IOException {
		Path pom = temporal.resolve("pom.xml");
		Files.writeString(pom, "<project><modules><module>otro</module></modules></project>");

		assertThat(Escaner.tieneModules(pom)).isTrue();
	}
}

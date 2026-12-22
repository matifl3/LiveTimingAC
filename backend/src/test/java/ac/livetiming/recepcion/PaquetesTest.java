package ac.livetiming.recepcion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * T-11: los record de entrada reproducen campo por campo la tabla «Paquetes» del protocolo
 * (spec general, «Protocolo UDP»), y lo que puede venir en null («sin dato») no es primitivo.
 */
class PaquetesTest {

	private static final List<String> CABECERA = List.of("sala", "emisor", "seq", "parte", "partes");

	@Test
	void paqueteSesionTieneLosCamposDelProtocolo() {
		assertThat(nombres(PaqueteSesion.class))
				.containsExactlyElementsOf(concatenar(CABECERA, List.of("pista", "layout", "tipo", "servidor", "autos")));
	}

	@Test
	void paqueteTimingTieneLosCamposDelProtocolo() {
		assertThat(nombres(PaqueteTiming.class)).containsExactlyElementsOf(concatenar(CABECERA, List.of("ts", "autos")));
	}

	@Test
	void autoSesionTieneLosCamposDelProtocolo() {
		assertThat(nombres(AutoSesion.class)).containsExactly("i", "piloto", "auto", "equipo");
	}

	@Test
	void autoTimingTieneLosCamposDelProtocolo() {
		assertThat(nombres(AutoTiming.class)).containsExactly("i", "pos", "posVivo", "vueltas", "spline", "x", "z", "vel",
				"actual", "ultima", "mejor", "boxes", "conectado");
	}

	/** Según «Validación en el backend», solo estos campos son obligatorios y nunca null. */
	@Test
	void soloLosCamposObligatoriosSonPrimitivos() {
		Map<Class<?>, Set<String>> obligatorios = Map.of(
				PaqueteSesion.class, Set.of("seq", "tipo"),
				PaqueteTiming.class, Set.of("seq", "ts"),
				AutoSesion.class, Set.of("i"),
				AutoTiming.class, Set.of("i"));

		obligatorios.forEach((tipo, campos) -> {
			for (RecordComponent c : tipo.getRecordComponents()) {
				assertThat(c.getType().isPrimitive())
						.as("%s.%s: primitivo solo si es obligatorio", tipo.getSimpleName(), c.getName())
						.isEqualTo(campos.contains(c.getName()));
			}
		});
	}

	@Test
	void unCampoNullQuedaComoSinDato() {
		AutoTiming auto = new AutoTiming(3, null, null, null, null, null, null, null, null, null, null, null, null);

		assertThat(auto.ultima()).isNull();
		assertThat(auto.mejor()).isNull();
		assertThat(auto.conectado()).isNull();
	}

	@Test
	void laListaDeAutosEsInmutable() {
		List<AutoSesion> autos = new ArrayList<>(List.of(new AutoSesion(0, "Piloto", "auto", "")));
		PaqueteSesion paquete = new PaqueteSesion("0123456789abcdef0123456789abcdef", "e1e48c61", 1, null, null,
				"monza", "", 2, "", autos);

		autos.clear();

		assertThat(paquete.autos()).hasSize(1);
		assertThatThrownBy(() -> paquete.autos().clear()).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void ambosPaquetesSonUnPaquete() {
		assertThat(Paquete.class.isSealed()).isTrue();
		assertThat(Paquete.class.getPermittedSubclasses()).containsExactlyInAnyOrder(PaqueteSesion.class, PaqueteTiming.class);
	}

	private static List<String> nombres(Class<?> tipo) {
		return Arrays.stream(tipo.getRecordComponents()).map(RecordComponent::getName).toList();
	}

	private static List<String> concatenar(List<String> a, List<String> b) {
		List<String> todo = new ArrayList<>(a);
		todo.addAll(b);
		return todo;
	}
}

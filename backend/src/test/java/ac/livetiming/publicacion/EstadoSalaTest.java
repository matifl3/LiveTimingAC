package ac.livetiming.publicacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import ac.livetiming.salas.EstadoAuto;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** La foto que ven REST y STOMP (RC). */
class EstadoSalaTest {

	private final JsonMapper json = JsonMapper.builder().build();

	@Test
	void contratoDeEstadoSalaCoincideConLaSpec() {
		JsonNode sala = json.valueToTree(foto(List.of(auto())));

		assertThat(sala.propertyNames()).containsExactlyInAnyOrder("codigo", "estado", "sinDatosMs", "pista",
				"layout", "tipo", "reinicios", "largadaVista", "anterior", "autos");
		assertThat(sala.get("autos").get(0).propertyNames()).containsExactlyInAnyOrder("i", "posicion", "piloto",
				"auto", "vueltas", "ultima", "mejor", "gapLider", "intervalo", "vueltasDoblado", "estado", "viejo",
				"mejorGlobal", "mejorPersonal", "ritmo", "versionVueltas", "cambioPosicion", "paradas", "boxesMs",
				"vueltasDesdeParada", "velocidadMaxima", "incidente", "spline");
		assertThat(sala.get("layout").isNull()).as("sin dato va como null, no se omite").isTrue();
		assertThat(sala.get("autos").get(0).get("gapLider").isNull()).isTrue();
		assertThat(Stream.of(EstadoSala.Estado.values()).map(e -> json.valueToTree(e).asString()))
				.containsExactly("activa", "sin_datos", "finalizada", "inactiva");
		assertThat(Stream.of(EstadoAuto.values()).map(e -> json.valueToTree(e).asString()))
				.containsExactly("en_pista", "boxes", "desconectado");
	}

	@Test
	void estadoSalaNoIncluyeClaveNiPinNiIp() {
		assertThat(campos()).doesNotContain("clave", "pin", "ip", "ipEmisor", "emisor");
	}

	@Test
	void laIpNoApareceEnLaFoto() {
		assertThat(campos()).noneMatch(campo -> campo.startsWith("ip") || campo.endsWith("Ip"));
	}

	@Test
	void laFotoNoCambiaSiCambiaLaListaDeOrigen() {
		List<AutoEstado> autos = new ArrayList<>(List.of(auto()));
		EstadoSala foto = foto(autos);

		autos.clear();

		assertThat(foto.autos()).hasSize(1);
	}

	private static List<String> campos() {
		return Stream.of(EstadoSala.class, AutoEstado.class)
				.flatMap(tipo -> Stream.of(tipo.getRecordComponents()))
				.map(RecordComponent::getName)
				.toList();
	}

	private static EstadoSala foto(List<AutoEstado> autos) {
		return new EstadoSala("0123456789abcdef", EstadoSala.Estado.ACTIVA, 0L, "monza", null, 2, 0, true, 0, autos);
	}

	private static AutoEstado auto() {
		return new AutoEstado(0, 1, "Ana", "tcr", 3, 90_000, 89_500, null, null, null, EstadoAuto.EN_PISTA, false,
				true, false, 90_000, 1, null, null, null, null, null, false, null);
	}
}

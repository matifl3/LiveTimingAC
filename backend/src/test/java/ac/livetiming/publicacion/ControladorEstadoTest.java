package ac.livetiming.publicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;
import tools.jackson.databind.json.JsonMapper;

/** {@code GET /api/salas/{código}/estado} (RB-15, RB-21, RC). */
class ControladorEstadoTest {

	private static final String CODIGO = "0123456789abcdef";

	private final JsonMapper json = JsonMapper.builder().build();
	private final List<Object> porStomp = new ArrayList<>();
	private final RelojFalso reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final PublicadorEstado publicador = new PublicadorEstado((codigo, mensaje) -> porStomp.add(mensaje),
			reloj, contadores);
	private final MockMvc web = MockMvcBuilders
			.standaloneSetup(new ControladorEstado(publicador, reloj, contadores)).build();

	@Test
	void restYStompEntreganLaMismaFoto() throws Exception {
		publicador.publicar(Map.of(CODIGO,
				new EstadoSala(CODIGO, EstadoSala.Estado.ACTIVA, null, "monza", null, 2, List.of())));

		MockHttpServletResponse respuesta = pedir(CODIGO);

		assertThat(respuesta.getStatus()).isEqualTo(200);
		assertThat(json.readTree(respuesta.getContentAsString(StandardCharsets.UTF_8)))
				.isEqualTo(json.readTree(json.writeValueAsString(porStomp.getLast())));
	}

	@Test
	void codigoSinSalaRespondeInactivaConHttp200() throws Exception {
		MockHttpServletResponse respuesta = pedir("ffffffffffffffff");

		assertThat(respuesta.getStatus()).isEqualTo(200);
		assertThat(respuesta.getContentAsString()).isEqualTo("{\"estado\":\"inactiva\"}");
	}

	@Test
	void codigoInvalidoDa400() throws Exception {
		for (String codigo : new String[] { "0123456789abcde", "0123456789abcdef0", "0123456789ABCDEF",
				"0123456789abcdeg", "x", "0123456789abcdef0123456789abcdef" }) {
			assertThat(pedir(codigo).getStatus()).as(codigo).isEqualTo(400);
		}
	}

	@Test
	void limitaA60PedidosPorMinutoPorIp() throws Exception {
		for (int k = 1; k <= 60; k++) {
			assertThat(pedir(CODIGO).getStatus()).as("pedido %d", k).isEqualTo(200);
		}

		MockHttpServletResponse sobra = pedir(CODIGO);

		assertThat(sobra.getStatus()).isEqualTo(429);
		assertThat(sobra.getContentAsString()).isEmpty();
		assertThat(sobra.getHeader("Retry-After")).isNull();
		assertThat(contadores.valor(ContadoresDiagnostico.LIMITADOS_REST)).isEqualTo(1);
		assertThat(pedir(CODIGO, "198.51.100.1").getStatus()).as("otra IP").isEqualTo(200);
		reloj.avanzar(Duration.ofMinutes(1));
		assertThat(pedir(CODIGO).getStatus()).as("minuto siguiente").isEqualTo(200);
	}

	@Test
	void cuentaTambienLosPedidosInvalidos() throws Exception {
		for (int k = 1; k <= 60; k++) {
			assertThat(pedir("x").getStatus()).isEqualTo(400);
		}

		assertThat(pedir(CODIGO).getStatus()).isEqualTo(429);
	}

	private MockHttpServletResponse pedir(String codigo) throws Exception {
		return pedir(codigo, "203.0.113.7");
	}

	private MockHttpServletResponse pedir(String codigo, String ip) throws Exception {
		return web.perform(get("/api/salas/{codigo}/estado", codigo).with(pedido -> {
			pedido.setRemoteAddr(ip);
			return pedido;
		})).andReturn().getResponse();
	}
}

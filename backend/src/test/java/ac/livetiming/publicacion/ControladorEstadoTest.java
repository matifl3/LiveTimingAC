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

/** Las rutas REST de una sala: {@code /estado}, {@code /vueltas} y {@code /anterior} (RB-15, RB-21, RB-27, RC). */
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
				new EstadoSala(CODIGO, EstadoSala.Estado.ACTIVA, null, "monza", null, 2, 0, false, 0, List.of())));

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

	@Test
	void tomaXForwardedForSoloDesdeElProxyLocal() throws Exception {
		for (String proxy : new String[] { "127.0.0.1", "127.0.0.2", "0:0:0:0:0:0:0:1" }) {
			reloj.avanzar(Duration.ofMinutes(1));
			agotar(proxy, "198.51.100.1");
			assertThat(estadoHttp(proxy, "198.51.100.1")).as("%s: mismo navegador", proxy).isEqualTo(429);
			assertThat(estadoHttp(proxy, "198.51.100.2")).as("%s: otro navegador", proxy).isEqualTo(200);
		}

		reloj.avanzar(Duration.ofMinutes(1));
		agotar("203.0.113.7", "198.51.100.1");
		assertThat(estadoHttp("203.0.113.7", "198.51.100.2")).as("sin proxy el encabezado no cuenta").isEqualTo(429);
	}

	@Test
	void usaElUltimoValorDeXForwardedFor() throws Exception {
		agotar("127.0.0.1", "192.0.2.1, 198.51.100.1");
		assertThat(estadoHttp("127.0.0.1", "192.0.2.99, 198.51.100.1")).as("lo anterior lo inventa el cliente")
				.isEqualTo(429);
		assertThat(estadoHttp("127.0.0.1", "198.51.100.1", "198.51.100.2")).as("manda el último encabezado")
				.isEqualTo(200);
		assertThat(estadoHttp("127.0.0.1", "198.51.100.2", "198.51.100.1")).isEqualTo(429);

		agotar("127.0.0.1", "2001:DB8::1");
		assertThat(estadoHttp("127.0.0.1", "2001:db8:0:0:0:0:0:1")).as("la misma IP escrita de otra forma")
				.isEqualTo(429);
	}

	@Test
	void sinXForwardedForValidoUsaLaConexion() throws Exception {
		agotar("127.0.0.1");

		for (String valor : new String[] { "", " ", "basura", "proxy.ejemplo", "999.1.1.1", "1.2.3", "198.51.100.1,",
				"198.51.100.1:443", "1::2::3", "::1%eth0" }) {
			assertThat(estadoHttp("127.0.0.1", valor)).as("[%s]", valor).isEqualTo(429);
		}
	}

	// ---------- T-118 ----------

	@Test
	void entregaLasVueltasDeLaSala() throws Exception {
		publicarVueltas();

		MockHttpServletResponse respuesta = pedirVueltas(CODIGO);

		assertThat(respuesta.getStatus()).isEqualTo(200);
		assertThat(json.readTree(respuesta.getContentAsString(StandardCharsets.UTF_8))).isEqualTo(json.readTree("""
				{"codigo":"0123456789abcdef","pista":"monza","layout":null,"tipo":2,"autos":[
				 {"i":0,"piloto":"Ana","auto":"tcr","version":3,"mediana":90000,"vueltas":[
				  {"numero":1,"tiempo":90000,"boxes":false,"cuenta":true},
				  {"numero":2,"tiempo":null,"boxes":true,"cuenta":false}]}]}
				"""));
	}

	@Test
	void vueltasDeSalaInactivaOCodigoInvalido() throws Exception {
		MockHttpServletResponse sinSala = pedirVueltas(CODIGO);

		assertThat(sinSala.getStatus()).isEqualTo(200);
		assertThat(sinSala.getContentAsString()).isEqualTo("{\"estado\":\"inactiva\"}");
		assertThat(pedirVueltas("x").getStatus()).isEqualTo(400);
	}

	@Test
	void vueltasTieneSuPropioLimite() throws Exception {
		for (int k = 1; k <= 60; k++) {
			assertThat(pedirVueltas(CODIGO).getStatus()).as("pedido %d", k).isEqualTo(200);
		}

		assertThat(pedirVueltas(CODIGO).getStatus()).isEqualTo(429);
		assertThat(contadores.valor(ContadoresDiagnostico.LIMITADOS_REST)).isEqualTo(1);
		assertThat(pedir(CODIGO).getStatus()).as("la tabla sigue teniendo su cupo").isEqualTo(200);
	}

	@Test
	void vueltasNoLlevaLaClave() throws Exception {
		publicarVueltas();

		assertThat(pedirVueltas(CODIGO).getContentAsString()).doesNotContain("clave", "emisor", "\"ip\"");
	}

	// ---------- T-158 ----------

	@Test
	void entregaElResultadoDeLaSesionAnterior() throws Exception {
		publicarFoto(1);
		publicarAnterior();

		MockHttpServletResponse respuesta = pedirAnterior(CODIGO);

		assertThat(respuesta.getStatus()).isEqualTo(200);
		assertThat(json.readTree(respuesta.getContentAsString(StandardCharsets.UTF_8))).isEqualTo(json.readTree("""
				{"numero":1,"pista":"monza","layout":"gp","tipo":2,"cierre":"sin_datos","autos":[
				 {"posicion":1,"piloto":"Ana","auto":"tcr","vueltas":12,"mejor":90000,"gapLider":null,
				  "vueltasDoblado":null}]}
				"""));
		assertThat(respuesta.getContentAsString()).doesNotContain("clave", "emisor", "\"ip\"");
	}

	@Test
	void anteriorSinResultadoDa404YSinSalaInactiva() throws Exception {
		MockHttpServletResponse sinSala = pedirAnterior(CODIGO);
		assertThat(sinSala.getStatus()).isEqualTo(200);
		assertThat(sinSala.getContentAsString()).isEqualTo("{\"estado\":\"inactiva\"}");
		assertThat(pedirAnterior("x").getStatus()).isEqualTo(400);

		publicarFoto(0);

		assertThat(pedirAnterior(CODIGO).getStatus()).isEqualTo(404);
	}

	@Test
	void anteriorTieneSuPropioLimite() throws Exception {
		publicarFoto(1);
		publicarAnterior();
		for (int k = 1; k <= 60; k++) {
			assertThat(pedirAnterior(CODIGO).getStatus()).as("pedido %d", k).isEqualTo(200);
		}

		assertThat(pedirAnterior(CODIGO).getStatus()).isEqualTo(429);
		assertThat(contadores.valor(ContadoresDiagnostico.LIMITADOS_REST)).isEqualTo(1);
		assertThat(pedir(CODIGO).getStatus()).as("la tabla sigue teniendo su cupo").isEqualTo(200);
		assertThat(pedirVueltas(CODIGO).getStatus()).as("y las vueltas también").isEqualTo(200);
	}

	private void publicarFoto(int anterior) {
		publicador.publicar(Map.of(CODIGO, new EstadoSala(CODIGO, EstadoSala.Estado.ACTIVA, null, "monza", null, 2, 0,
				false, anterior, List.of())));
	}

	private void publicarAnterior() {
		publicador.publicarAnteriores(Map.of(CODIGO, new ResultadoSesion(1, "monza", "gp", 2,
				ResultadoSesion.Cierre.SIN_DATOS,
				List.of(new ResultadoSesion.Auto(1, "Ana", "tcr", 12, 90_000, null, null)))));
	}

	private MockHttpServletResponse pedirAnterior(String codigo) throws Exception {
		return web.perform(get("/api/salas/{codigo}/anterior", codigo).with(pedido -> {
			pedido.setRemoteAddr("203.0.113.7");
			return pedido;
		})).andReturn().getResponse();
	}

	private void publicarVueltas() {
		publicador.publicarVueltas(Map.of(CODIGO, new VueltasSala(CODIGO, "monza", null, 2,
				List.of(new VueltasSala.Auto(0, "Ana", "tcr", 3, 90_000,
						List.of(new VueltasSala.Vuelta(1, 90_000, false, true),
								new VueltasSala.Vuelta(2, null, true, false)))))));
	}

	private MockHttpServletResponse pedirVueltas(String codigo) throws Exception {
		return web.perform(get("/api/salas/{codigo}/vueltas", codigo).with(pedido -> {
			pedido.setRemoteAddr("203.0.113.7");
			return pedido;
		})).andReturn().getResponse();
	}

	private void agotar(String conexion, String... reenviado) throws Exception {
		for (int k = 1; k <= 60; k++) {
			assertThat(estadoHttp(conexion, reenviado)).as("pedido %d", k).isEqualTo(200);
		}
	}

	/** El estado HTTP de un pedido con esa IP de conexión y esos encabezados X-Forwarded-For. */
	private int estadoHttp(String conexion, String... reenviado) throws Exception {
		var pedido = get("/api/salas/{codigo}/estado", CODIGO).with(p -> {
			p.setRemoteAddr(conexion);
			return p;
		});
		for (String valor : reenviado) {
			pedido.header("X-Forwarded-For", valor);
		}
		return web.perform(pedido).andReturn().getResponse().getStatus();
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

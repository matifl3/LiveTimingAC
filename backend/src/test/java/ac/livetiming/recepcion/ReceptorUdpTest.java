package ac.livetiming.recepcion;

import static ac.livetiming.recepcion.Datagramas.SESION;
import static ac.livetiming.recepcion.Datagramas.TIMING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import ac.livetiming.soporte.ContadoresDiagnostico;
import ac.livetiming.soporte.RelojFalso;

/**
 * T-20: receptor UDP (RB-01, RNF-5). Los tests con socket usan 127.0.0.1 y un puerto que elige el
 * sistema (C11); el resto llama directo a {@code procesar}, sin red.
 */
@ExtendWith(OutputCaptureExtension.class)
class ReceptorUdpTest {

	private static final InetSocketAddress IP;

	static {
		try {
			IP = new InetSocketAddress(InetAddress.getByName("203.0.113.7"), 50000);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private RelojFalso reloj;
	private ContadoresDiagnostico contadores;
	private List<Paquete> entregados;
	private ReceptorUdp receptor;

	@BeforeEach
	void crear() {
		reloj = new RelojFalso(Instant.parse("2026-01-01T00:00:00Z"));
		contadores = new ContadoresDiagnostico();
		entregados = new ArrayList<>();
		receptor = receptor(0, (paquete, origen) -> entregados.add(paquete));
	}

	@AfterEach
	void cerrar() {
		if (receptor.isRunning()) {
			receptor.stop();
		}
	}

	@Test
	void escuchaEnElPuerto9600ConBufferDe2048() {
		assertThat(ReceptorUdp.PUERTO_POR_DEFECTO).isEqualTo(9600);
		assertThat(ReceptorUdp.TAMANO_BUFFER).isEqualTo(2048);
	}

	@Test
	void recibeUnDatagramaPorLoopback() throws Exception {
		CountDownLatch entregado = new CountDownLatch(1);
		receptor = receptor(0, (paquete, origen) -> entregado.countDown());
		receptor.start();

		try (DatagramSocket cliente = new DatagramSocket()) {
			byte[] datos = TIMING.getBytes(StandardCharsets.US_ASCII);
			cliente.send(new DatagramPacket(datos, datos.length, InetAddress.getLoopbackAddress(),
					receptor.puertoLocal()));
		}

		assertThat(entregado.await(5, TimeUnit.SECONDS)).isTrue();
		assertThat(contadores.valor(ContadoresDiagnostico.RECIBIDOS)).isEqualTo(1);
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isZero();
	}

	@Test
	void entregaElPaqueteParseado() {
		procesar(SESION);

		assertThat(entregados).singleElement().isInstanceOf(PaqueteSesion.class);
		assertThat(contadores.valor(ContadoresDiagnostico.RECIBIDOS)).isEqualTo(1);
	}

	@Test
	void descartaDatagramaDe2048Bytes() {
		byte[] lleno = relleno(SESION, 2048);
		byte[] justo = relleno(SESION, 2047);

		receptor.procesar(lleno, lleno.length, IP);
		assertThat(entregados).as("2048 bytes: llenó el buffer, se considera truncado").isEmpty();
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isEqualTo(1);

		receptor.procesar(justo, justo.length, IP);
		assertThat(entregados).as("2047 bytes: se acepta, aunque supere los 1200 del protocolo").hasSize(1);
	}

	@Test
	void descartaLoQueNoEmpiezaConLlaveAntesDeParsear() {
		procesar(" " + SESION);
		procesar("hola");

		assertThat(entregados).isEmpty();
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isEqualTo(2);
	}

	@Test
	void limitaPorIpAntesDeCualquierFiltro() {
		for (int k = 0; k < 200; k++) {
			procesar("basura");
		}

		procesar(SESION);

		assertThat(entregados).as("la basura también cuenta para el límite por IP").isEmpty();
		assertThat(contadores.valor(ContadoresDiagnostico.LIMITADOS_IP)).isEqualTo(1);
		assertThat(contadores.valor(ContadoresDiagnostico.RECIBIDOS)).isEqualTo(201);
	}

	@Test
	void noArrancaSiElPuertoEstaOcupado() throws Exception {
		try (DatagramSocket ocupado = new DatagramSocket(0)) {
			ReceptorUdp otro = receptor(ocupado.getLocalPort(), (p, o) -> {
			});

			assertThatThrownBy(otro::start).isInstanceOf(IllegalStateException.class)
					.hasMessageContaining(String.valueOf(ocupado.getLocalPort()));
		}
	}

	@Test
	void sigueRecibiendoTrasUnError() {
		List<Paquete> recibidos = new ArrayList<>();
		receptor = receptor(0, (paquete, origen) -> {
			if (recibidos.isEmpty()) {
				recibidos.add(paquete);
				throw new IllegalStateException("falla de prueba");
			}
			recibidos.add(paquete);
		});

		procesar(SESION);
		procesar(TIMING);

		assertThat(recibidos).hasSize(2);
		assertThat(contadores.valor(ContadoresDiagnostico.INVALIDOS)).isEqualTo(1);
	}

	@Test
	void escribeElResumenAlCerrar(CapturedOutput salida) {
		receptor.start();
		procesar(SESION);

		receptor.stop();

		assertThat(receptor.isRunning()).isFalse();
		assertThat(salida.getOut()).contains("recibidos=1", "invalidos=0");
	}

	// ---------- T-46 ----------

	@Test
	void entregaElPaqueteConSuDireccionDeOrigen() {
		List<InetSocketAddress> origenes = new ArrayList<>();
		receptor = receptor(0, (paquete, origen) -> origenes.add(origen));

		procesar(SESION);

		assertThat(origenes).containsExactly(IP);
	}

	// ---------- T-21 ----------

	@Test
	void limitaASesentaPorSegundoPorEmisor() {
		for (int k = 1; k <= 60; k++) {
			procesar(TIMING);
		}
		assertThat(entregados).hasSize(60);

		procesar(TIMING);
		assertThat(entregados).as("el 61 del mismo segundo se descarta").hasSize(60);
		assertThat(contadores.valor(ContadoresDiagnostico.LIMITADOS_EMISOR)).isEqualTo(1);

		reloj.avanzar(java.time.Duration.ofSeconds(1));
		procesar(TIMING);
		assertThat(entregados).as("en el segundo siguiente vuelve a entrar").hasSize(61);
	}

	@Test
	void elLimitePorEmisorUsaElParSalaYEmisor() {
		for (int k = 1; k <= 61; k++) {
			procesar(TIMING);
		}

		procesar(TIMING.replace("\"emisor\":\"e1e48c61\"", "\"emisor\":\"00000002\""));
		procesar(TIMING.replace(Datagramas.CLAVE, "ffffffffffffffffffffffffffffffff"));

		assertThat(entregados).as("otro emisor de la misma sala y el mismo emisor en otra sala entran").hasSize(62);
		assertThat(contadores.valor(ContadoresDiagnostico.LIMITADOS_EMISOR)).isEqualTo(1);
	}

	@Test
	void elLimitePorEmisorSeAplicaDespuesDeParsear() {
		for (int k = 1; k <= 100; k++) {
			procesar("{basura");
		}

		procesar(TIMING);

		assertThat(entregados).as("lo inválido no consume el cupo del emisor").hasSize(1);
		assertThat(contadores.valor(ContadoresDiagnostico.LIMITADOS_EMISOR)).isZero();
	}

	private void procesar(String texto) {
		byte[] datos = texto.getBytes(StandardCharsets.UTF_8);
		receptor.procesar(datos, datos.length, IP);
	}

	private ReceptorUdp receptor(int puerto, BiConsumer<Paquete, InetSocketAddress> destino) {
		return new ReceptorUdp(puerto, new ParserPaquetes(contadores), contadores, reloj, destino);
	}

	/** El texto con espacios al final (JSON válido) hasta llegar al largo pedido. */
	private static byte[] relleno(String texto, int largo) {
		return (texto + " ".repeat(largo - texto.length())).getBytes(StandardCharsets.US_ASCII);
	}
}

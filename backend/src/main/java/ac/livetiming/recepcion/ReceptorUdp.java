package ac.livetiming.recepcion;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Optional;
import java.util.function.BiConsumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import ac.livetiming.salas.PaqueteRecibido;
import ac.livetiming.salas.ProcesadorPaquetes;
import ac.livetiming.soporte.ContadoresDiagnostico;

/**
 * Receptor UDP (RB-01): un hilo propio con un {@link DatagramSocket} (D2). Por cada datagrama, en este
 * orden: lo cuenta, aplica el límite por IP, descarta el de 2048 bytes (truncado) y lo que no empieza con
 * {@code {}, entrega el texto al parser y, si es válido, aplica el límite por emisor. No toca las salas: deja el paquete en la
 * cola del hilo escritor.
 */
@Component
public class ReceptorUdp implements SmartLifecycle {

	public static final int PUERTO_POR_DEFECTO = 9600;
	public static final int TAMANO_BUFFER = 2048;
	static final int TOPE_POR_IP = 200;
	static final int TOPE_POR_EMISOR = 60;

	private static final Logger LOG = LoggerFactory.getLogger(ReceptorUdp.class);

	private final int puerto;
	private final ParserPaquetes parser;
	private final ContadoresDiagnostico contadores;
	private final BiConsumer<Paquete, InetSocketAddress> destino;
	private final LimitadorVentana limitePorIp;
	/** Clave: sala y emisor, porque varios pilotos pueden compartir la IP pública. */
	private final LimitadorVentana limitePorEmisor;

	/** Manda los acks por este mismo socket; null en los tests que no los usan. */
	private final EmisorAcks acks;

	private volatile DatagramSocket socket;
	private volatile Thread hilo;

	@Autowired
	public ReceptorUdp(@Value("${livetiming.udp.puerto:" + PUERTO_POR_DEFECTO + "}") int puerto,
			ParserPaquetes parser, ContadoresDiagnostico contadores, Clock reloj, ProcesadorPaquetes procesador,
			EmisorAcks acks) {
		this(puerto, parser, contadores, reloj,
				(paquete, origen) -> procesador.encolar(new PaqueteRecibido(paquete, origen)), acks);
	}

	ReceptorUdp(int puerto, ParserPaquetes parser, ContadoresDiagnostico contadores, Clock reloj,
			BiConsumer<Paquete, InetSocketAddress> destino) {
		this(puerto, parser, contadores, reloj, destino, null);
	}

	ReceptorUdp(int puerto, ParserPaquetes parser, ContadoresDiagnostico contadores, Clock reloj,
			BiConsumer<Paquete, InetSocketAddress> destino, EmisorAcks acks) {
		this.acks = acks;
		this.puerto = puerto;
		this.parser = parser;
		this.contadores = contadores;
		this.destino = destino;
		this.limitePorIp = new LimitadorVentana(reloj, TOPE_POR_IP);
		this.limitePorEmisor = new LimitadorVentana(reloj, TOPE_POR_EMISOR);
	}

	/** Abre el socket y arranca el hilo. Si el puerto no se puede abrir, el backend no arranca. */
	@Override
	public void start() {
		try {
			socket = new DatagramSocket(new InetSocketAddress(puerto));
		} catch (SocketException e) {
			LOG.error("No se pudo abrir el puerto UDP {}: el backend no arranca", puerto, e);
			throw new IllegalStateException("No se pudo abrir el puerto UDP " + puerto, e);
		}
		if (acks != null) {
			acks.usar(socket);
		}
		hilo = new Thread(this::escuchar, "receptor-udp");
		hilo.setDaemon(true);
		hilo.start();
		LOG.info("Receptor UDP escuchando en el puerto {}", socket.getLocalPort());
	}

	/** Cierra el socket, espera al hilo y escribe el resumen de contadores en el log. */
	@Override
	public void stop() {
		DatagramSocket abierto = socket;
		if (abierto == null) {
			return;
		}
		abierto.close();
		try {
			hilo.join(1_000);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		socket = null;
		LOG.info("Receptor UDP cerrado. Contadores: {}", contadores.resumen());
	}

	@Override
	public boolean isRunning() {
		return socket != null;
	}

	int puertoLocal() {
		return socket.getLocalPort();
	}

	private void escuchar() {
		DatagramSocket abierto = socket;
		byte[] buffer = new byte[TAMANO_BUFFER];
		DatagramPacket datagrama = new DatagramPacket(buffer, buffer.length);
		while (!abierto.isClosed()) {
			try {
				datagrama.setLength(buffer.length);
				abierto.receive(datagrama);
				procesar(datagrama.getData(), datagrama.getLength(),
						(InetSocketAddress) datagrama.getSocketAddress());
			} catch (IOException e) {
				if (!abierto.isClosed()) {
					LOG.warn("Error al leer del socket UDP: {}", e.toString());
				}
			}
		}
	}

	/** Procesa un datagrama. Un error se cuenta como inválido y nunca corta el hilo. */
	void procesar(byte[] datos, int largo, InetSocketAddress origen) {
		try {
			contadores.incrementar(ContadoresDiagnostico.RECIBIDOS);
			if (!limitePorIp.permitir(origen.getAddress().getHostAddress())) {
				contadores.incrementar(ContadoresDiagnostico.LIMITADOS_IP);
				return;
			}
			if (largo >= TAMANO_BUFFER || largo == 0 || datos[0] != '{') {
				contadores.incrementar(ContadoresDiagnostico.INVALIDOS);
				return;
			}
			Optional<Paquete> paquete = parser.parsear(new String(datos, 0, largo, StandardCharsets.UTF_8));
			if (paquete.isEmpty()) {
				return;
			}
			if (!limitePorEmisor.permitir(paquete.get().sala() + ":" + paquete.get().emisor())) {
				contadores.incrementar(ContadoresDiagnostico.LIMITADOS_EMISOR);
				return;
			}
			destino.accept(paquete.get(), origen);
		} catch (RuntimeException e) {
			contadores.incrementar(ContadoresDiagnostico.INVALIDOS);
			LOG.warn("Error al procesar un datagrama de {}: {}", origen, e.toString());
		}
	}
}

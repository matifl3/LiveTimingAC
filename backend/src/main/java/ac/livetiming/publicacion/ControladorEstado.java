package ac.livetiming.publicacion;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import ac.livetiming.recepcion.LimitadorVentana;
import ac.livetiming.soporte.ContadoresDiagnostico;
import jakarta.servlet.http.HttpServletRequest;

/** La foto de una sala (RB-15), sus vueltas y el resultado de su sesión anterior, por REST. Lee las copias del publicador; nunca las salas (D5). */
@RestController
public class ControladorEstado {

	private static final Pattern CODIGO = Pattern.compile("[0-9a-f]{16}");

	private static final int PEDIDOS_POR_MINUTO = 60;
	private static final String REENVIADA = "X-Forwarded-For";
	private static final Pattern IPV4 = Pattern.compile("((25[0-5]|2[0-4]\\d|1?\\d?\\d)(\\.|$)){4}(?<!\\.)");
	private static final Pattern IPV6 = Pattern.compile("[0-9a-fA-F.]*:[0-9a-fA-F:.]*");

	private final PublicadorEstado publicador;
	private final ContadoresDiagnostico contadores;
	private final LimitadorVentana limite;
	/** Las vueltas tienen su propio cupo, para que el panel no deje sin pedidos a la tabla. */
	private final LimitadorVentana limiteDeVueltas;
	private final LimitadorVentana limiteDeAnterior;

	public ControladorEstado(PublicadorEstado publicador, Clock reloj, ContadoresDiagnostico contadores) {
		this.publicador = publicador;
		this.contadores = contadores;
		this.limite = new LimitadorVentana(reloj, PEDIDOS_POR_MINUTO, Duration.ofMinutes(1));
		this.limiteDeVueltas = new LimitadorVentana(reloj, PEDIDOS_POR_MINUTO, Duration.ofMinutes(1));
		this.limiteDeAnterior = new LimitadorVentana(reloj, PEDIDOS_POR_MINUTO, Duration.ofMinutes(1));
	}

	/**
	 * Un código sin sala no es un error: responde que está inactiva (RB-21). El límite por IP se controla antes
	 * de mirar el código, así los pedidos inválidos también cuentan (RB-17).
	 */
	@GetMapping("/api/salas/{codigo}/estado")
	public ResponseEntity<Object> estado(@PathVariable String codigo, HttpServletRequest pedido) {
		return responder(codigo, pedido, limite, publicador::foto);
	}

	/** Las vueltas guardadas de la sala, con las mismas respuestas que {@code /estado}. */
	@GetMapping("/api/salas/{codigo}/vueltas")
	public ResponseEntity<Object> vueltas(@PathVariable String codigo, HttpServletRequest pedido) {
		return responder(codigo, pedido, limiteDeVueltas, publicador::vueltas);
	}

	/** El resultado de la sesión anterior (RB-27); 404 si la sala existe y no tiene ninguno. */
	@GetMapping("/api/salas/{codigo}/anterior")
	public ResponseEntity<Object> anterior(@PathVariable String codigo, HttpServletRequest pedido) {
		ResponseEntity<Object> respuesta = responder(codigo, pedido, limiteDeAnterior, publicador::anterior);
		boolean sinResultado = respuesta.getBody() == EstadoSala.INACTIVA && publicador.foto(codigo).isPresent();
		return sinResultado ? ResponseEntity.notFound().build() : respuesta;
	}

	private ResponseEntity<Object> responder(String codigo, HttpServletRequest pedido, LimitadorVentana cupo,
			Function<String, Optional<?>> buscar) {
		if (!cupo.permitir(ipDelNavegador(pedido))) {
			contadores.incrementar(ContadoresDiagnostico.LIMITADOS_REST);
			return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
		}
		if (!CODIGO.matcher(codigo).matches()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código son 16 caracteres 0-9a-f");
		}
		return ResponseEntity.ok(buscar.apply(codigo).<Object>map(sala -> sala).orElse(EstadoSala.INACTIVA));
	}

	/**
	 * La IP del navegador (RB-20). Solo si la conexión llega del proxy local se le cree a
	 * {@code X-Forwarded-For}, y solo al último valor del último encabezado: es el que agrega el proxy.
	 */
	private static String ipDelNavegador(HttpServletRequest pedido) {
		Optional<InetAddress> conexion = ip(pedido.getRemoteAddr());
		if (conexion.isPresent() && conexion.get().isLoopbackAddress()) {
			List<String> encabezados = Collections.list(pedido.getHeaders(REENVIADA));
			if (!encabezados.isEmpty()) {
				String[] valores = encabezados.getLast().split(",", -1);
				Optional<InetAddress> reenviada = ip(valores[valores.length - 1].strip());
				if (reenviada.isPresent()) {
					return reenviada.get().getHostAddress();
				}
			}
		}
		return conexion.map(InetAddress::getHostAddress).orElse(pedido.getRemoteAddr());
	}

	/** Solo direcciones escritas como tales: un nombre nunca se resuelve. */
	private static Optional<InetAddress> ip(String texto) {
		boolean v4 = IPV4.matcher(texto).matches();
		if (!v4 && !IPV6.matcher(texto).matches()) {
			return Optional.empty();
		}
		try {
			// Entre corchetes, Java exige que sea una dirección IPv6 y no consulta el DNS.
			return Optional.of(InetAddress.getByName(v4 ? texto : "[" + texto + "]"));
		} catch (UnknownHostException e) {
			return Optional.empty();
		}
	}
}

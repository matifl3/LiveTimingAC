package ac.livetiming.publicacion;

import java.time.Clock;
import java.time.Duration;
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

/** La foto de una sala por REST (RB-15). Lee el mapa de fotos; nunca las salas (D5). */
@RestController
public class ControladorEstado {

	private static final Pattern CODIGO = Pattern.compile("[0-9a-f]{16}");

	private static final int PEDIDOS_POR_MINUTO = 60;

	private final PublicadorEstado publicador;
	private final ContadoresDiagnostico contadores;
	private final LimitadorVentana limite;

	public ControladorEstado(PublicadorEstado publicador, Clock reloj, ContadoresDiagnostico contadores) {
		this.publicador = publicador;
		this.contadores = contadores;
		this.limite = new LimitadorVentana(reloj, PEDIDOS_POR_MINUTO, Duration.ofMinutes(1));
	}

	/**
	 * Un código sin sala no es un error: responde que está inactiva (RB-21). El límite por IP se controla antes
	 * de mirar el código, así los pedidos inválidos también cuentan (RB-17).
	 */
	@GetMapping("/api/salas/{codigo}/estado")
	public ResponseEntity<Object> estado(@PathVariable String codigo, HttpServletRequest pedido) {
		if (!limite.permitir(pedido.getRemoteAddr())) {
			contadores.incrementar(ContadoresDiagnostico.LIMITADOS_REST);
			return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
		}
		if (!CODIGO.matcher(codigo).matches()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código son 16 caracteres 0-9a-f");
		}
		return ResponseEntity.ok(publicador.foto(codigo).<Object>map(foto -> foto).orElse(EstadoSala.INACTIVA));
	}
}

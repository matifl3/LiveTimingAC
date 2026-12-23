package ac.livetiming.publicacion;

import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** La foto de una sala por REST (RB-15). Lee el mapa de fotos; nunca las salas (D5). */
@RestController
public class ControladorEstado {

	private static final Pattern CODIGO = Pattern.compile("[0-9a-f]{16}");

	private final PublicadorEstado publicador;

	public ControladorEstado(PublicadorEstado publicador) {
		this.publicador = publicador;
	}

	/** Un código sin sala no es un error: responde que está inactiva (RB-21). */
	@GetMapping("/api/salas/{codigo}/estado")
	public Object estado(@PathVariable String codigo) {
		if (!CODIGO.matcher(codigo).matches()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código son 16 caracteres 0-9a-f");
		}
		return publicador.foto(codigo).<Object>map(foto -> foto).orElse(EstadoSala.INACTIVA);
	}
}

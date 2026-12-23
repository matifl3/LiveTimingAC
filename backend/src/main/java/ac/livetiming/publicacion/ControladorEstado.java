package ac.livetiming.publicacion;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** La foto de una sala por REST (RB-15). Lee el mapa de fotos; nunca las salas (D5). */
@RestController
public class ControladorEstado {

	private final PublicadorEstado publicador;

	public ControladorEstado(PublicadorEstado publicador) {
		this.publicador = publicador;
	}

	/** Un código sin sala no es un error: responde que está inactiva (RB-21). */
	@GetMapping("/api/salas/{codigo}/estado")
	public Object estado(@PathVariable String codigo) {
		return publicador.foto(codigo).<Object>map(foto -> foto).orElse(EstadoSala.INACTIVA);
	}
}

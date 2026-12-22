package ac.livetiming.recepcion;

import java.util.function.Consumer;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Datagramas válidos de prueba, para modificarles un solo campo por test. */
final class Datagramas {

	static final String CLAVE = "0123456789abcdef0123456789abcdef";

	private static final JsonMapper JSON = JsonMapper.builder().build();

	static final String SESION = """
			{"t":"sesion","sala":"%s","emisor":"e1e48c61","seq":7,"pista":"monza","layout":"","tipo":2,"servidor":"",\
			"autos":[{"i":0,"piloto":"Ana","auto":"tcr","equipo":""},{"i":1,"piloto":"Beto","auto":"tcr","equipo":""}]}"""
			.formatted(CLAVE);

	static final String TIMING = """
			{"t":"timing","sala":"%s","emisor":"e1e48c61","seq":8,"ts":2453,"autos":[\
			{"i":0,"pos":1,"posVivo":1,"vueltas":3,"spline":0.25,"x":-171.0,"z":86.8,"vel":100.6,"actual":10800,\
			"ultima":91234,"mejor":90876,"boxes":false,"conectado":true},\
			{"i":1,"pos":2,"posVivo":2,"vueltas":3,"spline":0.2,"x":-160.0,"z":80.1,"vel":99.2,"actual":10500,\
			"ultima":91500,"mejor":91000,"boxes":false,"conectado":true}]}""".formatted(CLAVE);

	private Datagramas() {
	}

	/** Devuelve el datagrama base con el cambio aplicado sobre el objeto raíz. */
	static String modificar(String base, Consumer<ObjectNode> cambio) {
		ObjectNode raiz = (ObjectNode) JSON.readTree(base);
		cambio.accept(raiz);
		return JSON.writeValueAsString(raiz);
	}

	/** Devuelve el datagrama base con el cambio aplicado sobre el primer auto. */
	static String modificarAuto(String base, Consumer<ObjectNode> cambio) {
		return modificar(base, raiz -> cambio.accept((ObjectNode) ((ArrayNode) raiz.get("autos")).get(0)));
	}
}

package ac.livetiming.constitucion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.MalformedInputException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Herramientas de los tests de constitución: buscan texto prohibido en el código fuente
 * y leen las dependencias del pom. No dependen de Spring.
 */
final class Escaner {

	/** Dependencias directas permitidas por el principio 1 (C1). */
	static final Set<String> DEPENDENCIAS_PERMITIDAS = Set.of(
			"spring-boot-starter-webmvc",
			"spring-boot-starter-websocket",
			"spring-boot-starter-validation",
			"spring-boot-starter-webmvc-test",
			"spring-boot-starter-websocket-test",
			"spring-boot-starter-validation-test");

	private Escaner() {
	}

	/** Devuelve «ruta:línea: texto» por cada línea que cumple el patrón. Si la carpeta no existe, no hay resultados. */
	static List<String> buscar(Path raiz, Pattern patron, Predicate<Path> excluir) {
		List<String> hallazgos = new ArrayList<>();
		if (!Files.isDirectory(raiz)) {
			return hallazgos;
		}
		try (Stream<Path> archivos = Files.walk(raiz)) {
			archivos.filter(Files::isRegularFile).filter(excluir.negate()).forEach(archivo -> {
				try {
					List<String> lineas = Files.readAllLines(archivo);
					for (int i = 0; i < lineas.size(); i++) {
						if (patron.matcher(lineas.get(i)).find()) {
							hallazgos.add(archivo + ":" + (i + 1) + ": " + lineas.get(i).trim());
						}
					}
				} catch (MalformedInputException e) {
					// archivo binario: no es código fuente
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			});
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return hallazgos;
	}

	/** Los tests de constitución contienen a propósito el texto prohibido, así que no se escanean. */
	static boolean esDeConstitucion(Path archivo) {
		return archivo.toString().replace('\\', '/').contains("/constitucion/");
	}

	/** Nombres (artifactId) de las dependencias directas del proyecto. */
	static List<String> dependencias(Path pom) {
		Element proyecto = leer(pom);
		List<String> nombres = new ArrayList<>();
		for (Node hijo = proyecto.getFirstChild(); hijo != null; hijo = hijo.getNextSibling()) {
			if (hijo instanceof Element e && e.getTagName().equals("dependencies")) {
				for (Node dep = e.getFirstChild(); dep != null; dep = dep.getNextSibling()) {
					if (dep instanceof Element d && d.getTagName().equals("dependency")) {
						nombres.add(d.getElementsByTagName("artifactId").item(0).getTextContent().trim());
					}
				}
			}
		}
		return nombres;
	}

	/** Dependencias directas que no están en la lista permitida. */
	static List<String> noPermitidas(Path pom) {
		return dependencias(pom).stream().filter(d -> !DEPENDENCIAS_PERMITIDAS.contains(d)).toList();
	}

	static boolean tieneModules(Path pom) {
		Element proyecto = leer(pom);
		for (Node hijo = proyecto.getFirstChild(); hijo != null; hijo = hijo.getNextSibling()) {
			if (hijo instanceof Element e && e.getTagName().equals("modules")) {
				return true;
			}
		}
		return false;
	}

	private static Element leer(Path pom) {
		try {
			return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(pom.toFile()).getDocumentElement();
		} catch (Exception e) {
			throw new IllegalStateException("No se pudo leer " + pom, e);
		}
	}
}

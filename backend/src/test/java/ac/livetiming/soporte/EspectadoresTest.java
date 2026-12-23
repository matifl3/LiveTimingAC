package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;

import ac.livetiming.publicacion.ControlEspectadores;

/** Hasta 3 conexiones STOMP por código (RB-18). */
class EspectadoresTest {

	private static final String CODIGO = "0123456789abcdef";
	private static final String OTRO = "fedcba9876543210";

	private final ContadoresDiagnostico contadores = new ContadoresDiagnostico();
	private final ControlEspectadores control = new ControlEspectadores();
	private final ChannelInterceptor filtro = new ConfiguracionWebSocket("", control, contadores).filtroDeClientes();

	@Test
	void aceptaTresEspectadores() {
		for (String sesion : new String[] { "a", "b", "c" }) {
			suscribir(sesion, CODIGO);
		}

		assertThat(contadores.valor(ContadoresDiagnostico.ESPECTADORES_RECHAZADOS)).isZero();
	}

	@Test
	void rechazaElCuarto() {
		llenar();

		assertThatThrownBy(() -> suscribir("d", CODIGO)).isInstanceOf(MessagingException.class)
				.hasMessage("sala_llena");

		assertThat(contadores.valor(ContadoresDiagnostico.ESPECTADORES_RECHAZADOS)).isEqualTo(1);
		suscribir("d", OTRO);
	}

	@Test
	void cuentaPorCodigoSinSala() {
		// No existe ninguna sala: el tope es del código.
		llenar();

		assertThatThrownBy(() -> suscribir("d", CODIGO)).hasMessage("sala_llena");
	}

	@Test
	void rechazaUnaSegundaSuscripcionDeLaMismaConexion() {
		suscribir("a", CODIGO);

		for (String codigo : new String[] { CODIGO, OTRO }) {
			assertThatThrownBy(() -> suscribir("a", codigo)).as(codigo).isInstanceOf(MessagingException.class);
		}

		assertThat(contadores.valor(ContadoresDiagnostico.SUSCRIPCIONES_RECHAZADAS)).isEqualTo(2);
		assertThat(contadores.valor(ContadoresDiagnostico.ESPECTADORES_RECHAZADOS)).isZero();
		suscribir("b", CODIGO);
		suscribir("c", CODIGO);
	}

	@Test
	void nuncaPasaDeTresConSuscripcionesSimultaneas() throws Exception {
		try (ExecutorService hilos = Executors.newFixedThreadPool(16)) {
			for (int ronda = 0; ronda < 50; ronda++) {
				String codigo = "%016x".formatted(ronda);
				CountDownLatch largada = new CountDownLatch(1);
				List<Future<Boolean>> intentos = new ArrayList<>();
				for (int n = 0; n < 16; n++) {
					String sesion = ronda + "-" + n;
					intentos.add(hilos.submit(() -> {
						largada.await();
						try {
							suscribir(sesion, codigo);
							return true;
						} catch (MessagingException e) {
							return false;
						}
					}));
				}
				largada.countDown();
				int aceptados = 0;
				for (Future<Boolean> intento : intentos) {
					aceptados += intento.get(5, TimeUnit.SECONDS) ? 1 : 0;
				}
				assertThat(aceptados).isEqualTo(3);
			}
		}
	}

	private void llenar() {
		suscribir("a", CODIGO);
		suscribir("b", CODIGO);
		suscribir("c", CODIGO);
	}

	private void suscribir(String sesion, String codigo) {
		SimpMessageHeaderAccessor cabeceras = SimpMessageHeaderAccessor.create(SimpMessageType.SUBSCRIBE);
		cabeceras.setSessionId(sesion);
		cabeceras.setSubscriptionId("0");
		cabeceras.setDestination("/topic/sala/" + codigo);
		filtro.preSend(MessageBuilder.createMessage(new byte[0], cabeceras.getMessageHeaders()), null);
	}
}

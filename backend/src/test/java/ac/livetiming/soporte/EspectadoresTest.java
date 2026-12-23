package ac.livetiming.soporte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import ac.livetiming.publicacion.ControlEspectadores;
import ac.livetiming.publicacion.ControlEspectadores.Resultado;
import ac.livetiming.publicacion.ControladorEstado;
import ac.livetiming.publicacion.PublicadorEstado;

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

	@Test
	void restNoCuenta() throws Exception {
		Clock reloj = new RelojFalso(Instant.EPOCH);
		PublicadorEstado publicador = new PublicadorEstado((codigo, mensaje) -> {
		}, reloj, contadores);
		MockMvc web = MockMvcBuilders
				.standaloneSetup(new ControladorEstado(publicador, reloj, contadores)).build();
		for (int k = 0; k < 10; k++) {
			assertThat(web.perform(get("/api/salas/{codigo}/estado", CODIGO)).andReturn().getResponse().getStatus())
					.isEqualTo(200);
		}

		llenar();
	}

	@Test
	void liberaElLugarAlDesconectar() {
		// Con un contexto de Spring mínimo se prueba también que el control escucha el evento.
		try (var contexto = new AnnotationConfigApplicationContext(ControlEspectadores.class)) {
			ControlEspectadores delContexto = contexto.getBean(ControlEspectadores.class);
			for (String sesion : new String[] { "a", "b", "c" }) {
				delContexto.suscribir(sesion, null, "0", CODIGO);
			}

			contexto.publishEvent(desconexion("b"));
			contexto.publishEvent(desconexion("b"));
			contexto.publishEvent(desconexion("nunca-suscrita"));

			assertThat(delContexto.suscribir("d", null, "0", CODIGO)).isEqualTo(Resultado.ACEPTADA);
			assertThat(delContexto.suscribir("e", null, "0", CODIGO)).isEqualTo(Resultado.SALA_LLENA);
		}
	}

	@Test
	void liberaElLugarAlCancelar() {
		llenar();

		cancelar("a", "otro-id");
		assertThatThrownBy(() -> suscribir("d", CODIGO)).as("ese id no es su suscripción").hasMessage("sala_llena");
		cancelar("a", "0");

		suscribir("d", CODIGO);
		assertThatThrownBy(() -> suscribir("a", CODIGO)).as("la que canceló vuelve a la fila")
				.hasMessage("sala_llena");
	}

	/** El cierre llega desde otro hilo justo cuando la suscripción ya miró que la sesión seguía abierta. */
	@Test
	void unCierreSimultaneoConLaSuscripcionNoDejaElLugarTomado() throws Exception {
		Thread[] cierre = new Thread[1];
		Map<String, Object> atributos = new ConcurrentHashMap<>() {
			@Override
			public boolean containsKey(Object clave) {
				boolean estaba = super.containsKey(clave);
				cierre[0] = new Thread(() -> control.cerrar("a", this));
				cierre[0].start();
				// Hasta que termine o quede esperando a que termine la suscripción.
				while (cierre[0].isAlive() && cierre[0].getState() != Thread.State.BLOCKED) {
					Thread.onSpinWait();
				}
				return estaba;
			}
		};

		control.suscribir("a", atributos, "0", CODIGO);
		cierre[0].join(5_000);

		for (String sesion : new String[] { "b", "c", "d" }) {
			suscribir(sesion, CODIGO);
		}
	}

	private static SessionDisconnectEvent desconexion(String sesion) {
		return new SessionDisconnectEvent(sesion, MessageBuilder.withPayload(new byte[0]).build(), sesion,
				CloseStatus.NORMAL);
	}

	private void cancelar(String sesion, String id) {
		SimpMessageHeaderAccessor cabeceras = SimpMessageHeaderAccessor.create(SimpMessageType.UNSUBSCRIBE);
		cabeceras.setSessionId(sesion);
		cabeceras.setSubscriptionId(id);
		filtro.preSend(MessageBuilder.createMessage(new byte[0], cabeceras.getMessageHeaders()), null);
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

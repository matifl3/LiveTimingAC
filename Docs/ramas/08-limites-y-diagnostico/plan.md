# Plan: Límites, espectadores y diagnóstico

**Rama:** `feature/limites-y-diagnostico`  
**Depende de:** [02](../02-parser-paquetes/), [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-75 a T-80  
**Cubre:** RF: — · otros: RB-17 (límite REST), RB-18, RB-20, RNF-8, RNF-9  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `recepcion` | `LimitadorVentana` | Contadores por clave (IP, emisor, IP del navegador) en ventanas de 1 s o 1 min. Se usa en tres lugares con distintos topes. | RB-01, RB-17, RNF-9 |
| `publicacion` | `ControladorEstado` | `GET /api/salas/{código}/estado`. Lee el mapa de fotos; nunca lee `Sala`. Aplica el límite de 60 pedidos por minuto. | RB-15, RB-21, RC |
| `publicacion` | `ControlEspectadores` | Cuenta conexiones STOMP suscritas por código y rechaza la cuarta. Libera el lugar al cancelar la suscripción y con `SessionDisconnectEvent`. | RB-18 |
| `soporte` | `ConfiguracionWebSocket` | Canal de entrada de un solo hilo, heartbeats de 10 s en el broker simple y el control de espectadores en el canal de entrada. | RB-18 |
| `soporte` | `ContadoresDiagnostico` | Contadores atómicos y un resumen en el log cada 60 s. | RNF-8, C7 |

## Modelo de datos

Contadores por código: conjunto de sesiones STOMP suscritas, actualizado de forma atómica (`compute` del mapa concurrente); la entrada se borra al quedar vacía. Contadores por clave: pedidos por minuto por IP del navegador. Todos son estructuras atómicas o mapas concurrentes del JDK, fuera de `Sala`.

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D7 | **Límites hechos a mano** (ventana fija de 1 s o 1 min, por clave). El propio limitador borra las claves vencidas cuando pasó 1 minuto desde la última limpieza, con el tiempo del `Clock`. | La constitución no permite librerías de rate limit (C1), y la regla es simple. Limpiar dentro del limitador no depende del `Tick`, que llega en la rama 3, y es determinista con `RelojFalso`. | Bucket4j o Resilience4j. Limpiar desde el `Tick`: ataría el receptor al hilo escritor. | RB-01, RB-17, RNF-9 |
| D8 | **Contar espectadores en la suscripción STOMP**, por código, con un interceptor, y liberar el lugar al cancelar o al desconectarse. | La regla es por sala, y el código solo se conoce al suscribirse. Contar por código no depende de que la sala exista. REST no cuenta. | Contar al abrir el WebSocket, antes de saber a qué sala va. Contar solo con la sala creada: podría haber más de 3. | RB-18 |
| D18 | **Un solo hilo para los mensajes entrantes del WebSocket.** | Por ese canal solo pasan conexiones, suscripciones, desconexiones y heartbeats. El rechazo sigue saliendo como trama `ERROR`. Probado con 3000 clientes que se suscriben y se van: con el pool por defecto quedaban huérfanas; con un hilo, ninguna. | `setPreserveReceiveOrder(true)`: ordena igual, pero el rechazo del interceptor ya no manda la trama `ERROR`, y de ella depende `sala_llena`. | RB-15, RB-18 |

## Estrategia de tests

- `@SpringBootTest` para el interceptor de suscripciones.
- Un test por contador de diagnóstico dentro de la regla que lo incrementa.
- La desconexión se prueba publicando `SessionDisconnectEvent` y llamando al interceptor directamente, sin sockets ni esperas (C11).

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-17 | `limitaA60PedidosPorMinutoPorIp`, `limitaConVentanaDeUnMinuto`, `cuentaTambienLosPedidosInvalidos` |
| RB-15 | `procesaLaEntradaDelWebSocketConUnSoloHilo` |
| RB-18 | `aceptaTresEspectadores`, `rechazaElCuarto`, `restNoCuenta`, `liberaElLugarAlDesconectar`, `liberaElLugarAlCancelar`, `reinicioConservaEspectadores`, `cuentaPorCodigoSinSala`, `rechazaUnaSegundaSuscripcionDeLaMismaConexion`, `nuncaPasaDeTresConSuscripcionesSimultaneas`, `mandaHeartbeatsCada10Segundos` |
| RB-20 | `tomaXForwardedForSoloDesdeElProxyLocal`, `usaElUltimoValorDeXForwardedFor`, `sinXForwardedForValidoUsaLaConexion` |

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

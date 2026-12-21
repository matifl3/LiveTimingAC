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
| `publicacion` | `ControlEspectadores` | Cuenta suscripciones STOMP por sala y rechaza la cuarta. | RB-18 |
| `soporte` | `ContadoresDiagnostico` | Contadores atómicos y un resumen en el log cada 60 s. | RNF-8, C7 |

## Modelo de datos

Contadores por sala: conjunto de sesiones STOMP suscritas. Contadores por clave: pedidos por minuto por IP del navegador. Todos son estructuras atómicas o mapas concurrentes del JDK, fuera de `Sala`.

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D7 | **Límites hechos a mano** (ventana fija de 1 s o 1 min, por clave) y limpiados en el `Tick`. | La constitución no permite librerías de rate limit (C1), y la regla es simple. | Bucket4j o Resilience4j. | RB-01, RB-17, RNF-9 |
| D8 | **Contar espectadores en la suscripción STOMP** con un interceptor, y liberar el lugar al desconectarse. | La regla es por sala, y la sala solo se conoce al suscribirse. REST no cuenta. | Contar al abrir el WebSocket, antes de saber a qué sala va. | RB-18 |

## Estrategia de tests

- `@SpringBootTest` para el interceptor de suscripciones.
- Un test por contador de diagnóstico dentro de la regla que lo incrementa.

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-17 | `borraLaSalaALos10Minutos`, `publicaInactivaAlBorrar`, `limitaA60PedidosPorMinutoPorIp` |
| RB-18 | `aceptaTresEspectadores`, `rechazaElCuarto`, `restNoCuenta`, `liberaElLugarAlDesconectar` |
| RB-20 | `tomaXForwardedForSoloDesdeElProxyLocal` |

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

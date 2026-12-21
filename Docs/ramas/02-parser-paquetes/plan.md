# Plan: Parser de paquetes y receptor UDP

**Rama:** `feature/parser-paquetes`  
**Depende de:** [01](../01-esqueleto-backend/)  
**Tareas:** T-09 a T-21  
**Cubre:** RF: — · otros: PU, RB-01, RNF-5, C6, C7  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `recepcion` | `ReceptorUdp` | Hilo propio con `DatagramSocket` en el puerto 9600 y buffer de 2048 bytes. Descarta lo que no empieza con `{`, aplica el límite por IP y entrega el texto al parser. No toca las salas. | RB-01, RNF-5 |
| `recepcion` | `ParserPaquetes` | Convierte el JSON en `PaqueteSesion` o `PaqueteTiming`. Valida campos obligatorios, formato y rangos. Un auto fuera de rango se descarta solo a él. | RB-01, PU |
| `recepcion` | `LimitadorVentana` | Contadores por clave (IP, emisor, IP del navegador) en ventanas de 1 s o 1 min. Se usa en tres lugares con distintos topes. | RB-01, RB-17, RNF-9 |
| `soporte` | `ContadoresDiagnostico` | Contadores atómicos y un resumen en el log cada 60 s. | RNF-8, C7 |

## Modelo de datos

Los `record` de entrada (`PaqueteSesion`, `PaqueteTiming`, `AutoSesion`, `AutoTiming`) reproducen campo por campo la tabla «Paquetes» del protocolo. Son inmutables y no guardan estado. `null` queda como «sin dato».

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D2 | **`DatagramSocket` con un hilo propio** para el receptor UDP. | Es la API del JDK, no suma dependencias y la lógica del receptor es mínima (C1). | Netty o Spring Integration UDP. Dependencias fuera de la lista. | RB-01 |
| D3 | **Jackson**, que ya viene con Spring Boot web, para el parser. En Spring Boot 4.x es Jackson 3 (paquetes `tools.jackson...`). | Cero dependencias nuevas y rechaza JSON mal formado. Se valida a mano lo que la spec pide. | Parser escrito a mano. Más código propio, más bugs y sin beneficio. | PU, RB-01 |
| D7 | **Límites hechos a mano** (ventana fija de 1 s o 1 min, por clave) y limpiados en el `Tick`. | La constitución no permite librerías de rate limit (C1), y la regla es simple. | Bucket4j o Resilience4j. | RB-01, RB-17, RNF-9 |

## Estrategia de tests

- Contrato: los fixtures reales de `src/test/resources/datagramas/` entran por el parser.
- El limitador se prueba con `RelojFalso`.

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-01 | `descartaLoQueNoEmpiezaConLlave`, `limitaACienPaquetesPorSegundoPorIp`, `limitaATreintaPorSegundoPorEmisor`, `exigeTSalaEmisorYSeq` |
| PU | `parseaDatagramasRealesDeSesion`, `parseaDatagramasRealesDeTiming`, `descartaAutoFueraDeRangoSinTirarElPaquete` |

### Verificación manual

- `ReceptorUdp` no tiene test automático con socket: se prueba a mano con `python tests/correr_app.py` contra `127.0.0.1:9600` (T-20).

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

# Plan: Parser de paquetes y receptor UDP

**Rama:** `feature/parser-paquetes`  
**Depende de:** [01](../01-esqueleto-backend/)  
**Tareas:** T-09 a T-21  
**Cubre:** RF: — · otros: PU, RB-01, RNF-5, RNF-8 (contadores de esta rama), RNF-9, C6, C7, C9, C11  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `recepcion` | `ReceptorUdp` | Hilo propio con `DatagramSocket` en el puerto configurable (9600 por defecto, 0 en los tests) y buffer de 2048 bytes. Aplica el límite por IP, descarta lo que no empieza con `{` y los de 2048 bytes, y entrega el texto al parser. No toca las salas. | RB-01, RNF-5 |
| `recepcion` | `ParserPaquetes` | Convierte el JSON en `PaqueteSesion` o `PaqueteTiming`. Valida campos obligatorios, formato y rangos. Un auto fuera de rango se descarta solo a él. | RB-01, PU |
| `recepcion` | `LimitadorVentana` | Contadores por clave en ventanas fijas de 1 s (IP: 200, par `sala`+`emisor`: 60). Borra solo las claves vencidas. La ventana de 1 min se agrega en la rama 8. | RB-01, RNF-9 |
| `soporte` | `ContadoresDiagnostico` | Contadores atómicos por nombre (`recibidos`, `invalidos`, `autos_descartados`, `limitados_ip`, `limitados_emisor`) y un método que arma el resumen. El resumen cada 60 s llega en la rama 8. | RNF-8, C7 |

## Modelo de datos

Los `record` de entrada (`PaqueteSesion`, `PaqueteTiming`, `AutoSesion`, `AutoTiming`) reproducen campo por campo la tabla «Paquetes» del protocolo. `PaqueteSesion` y `PaqueteTiming` implementan la `sealed interface Paquete`, con la cabecera común (`sala`, `emisor`, `seq`, `parte`, `partes`): es lo que devuelve el parser, y cumple C3 porque tiene dos implementaciones. Son inmutables y no guardan estado. `null` queda como «sin dato».

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D2 | **`DatagramSocket` con un hilo propio** para el receptor UDP. | Es la API del JDK, no suma dependencias y la lógica del receptor es mínima (C1). | Netty o Spring Integration UDP. Dependencias fuera de la lista. | RB-01 |
| D3 | **Jackson**, que ya viene con Spring Boot web, para el parser. En Spring Boot 4.x es Jackson 3 (paquetes `tools.jackson...`). | Cero dependencias nuevas y rechaza JSON mal formado. Se valida a mano lo que la spec pide. | Parser escrito a mano. Más código propio, más bugs y sin beneficio. | PU, RB-01 |
| D7 | **Límites hechos a mano** (ventana fija de 1 s o 1 min, por clave). El propio limitador borra las claves vencidas cuando pasó 1 minuto desde la última limpieza, con el tiempo del `Clock`. | La constitución no permite librerías de rate limit (C1), y la regla es simple. Limpiar dentro del limitador no depende del `Tick`, que llega en la rama 3, y es determinista con `RelojFalso`. | Bucket4j o Resilience4j. Limpiar desde el `Tick`: ataría el receptor al hilo escritor. | RB-01, RB-17, RNF-9 |

## Estrategia de tests

- Contrato: los fixtures reales de `src/test/resources/datagramas/` entran por el parser.
- El limitador se prueba con `RelojFalso`.
- Cada caso de descarte de «Validación en el backend» tiene su test (C7).
- El receptor se prueba con un socket en `127.0.0.1` y el puerto 0 (C11). Los `@SpringBootTest` fijan el puerto 0 para no abrir el 9600.

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-01 | `descartaLoQueNoEmpiezaConLlave`, `descartaDatagramaDe2048Bytes`, `limitaADoscientosPaquetesPorSegundoPorIp`, `limitaASesentaPorSegundoPorEmisor`, `exigeTSalaEmisorYSeq`, `escuchaEnElPuerto9600ConBufferDe2048`, `recibeUnDatagramaPorLoopback` |
| PU | `parseaDatagramasRealesDeSesion`, `parseaDatagramasRealesDeTiming`, `descartaAutoFueraDeRangoSinTirarElPaquete`, `rechazaTAckODesconocido`, `validaParteYPartes`, `exigeCamposDeCabeceraDeSesionYTiming`, `descartaTextoDeCabeceraDeMasDe64`, `descartaJsonConBasuraOClavesRepetidas`, `ignoraCamposDesconocidos`, `exigeEnterosSinDecimales`, `descartaIRepetidoConservandoElPrimero`, `descartaPaqueteSiSeDescartanTodosLosAutos`, `aceptaAutosVacio`, `cuentaLosCaracteresDespuesDeDecodificar` |
| RNF-8 | `cuentaAutosDescartados`, `escribeElResumenAlCerrar` |
| RNF-9 | `limpiaLasClavesVencidas` |

### Verificación manual

- Además de los tests por loopback, se corre `python tests/correr_app.py` contra el backend levantado en el puerto 9600 y, al cerrarlo, el resumen del log muestra `recibidos` mayor que 0 e `invalidos` en 0 (T-20).

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

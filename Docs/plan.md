# Plan de implementación: Live timing AC

Fuentes: `docs/constitucion.md` (principios C1 a C15) y `Spec Live timing para Assetto Corsa.md`.
**Este es el plan maestro:** arquitectura, modelo de datos y decisiones compartidas. El detalle de cada rama (spec, plan y tareas) está en `docs/ramas/`, con el índice en `docs/task.md`.

Este plan no tiene código: define módulos, datos, decisiones y tests. Cubre el **MVP**; lo marcado V2 en la spec queda fuera. El despliegue (rama 11) se hace al final de V2.

## 0. Identificadores usados

La spec no numera sus requisitos. Para poder trazar, este plan les pone ID:

| ID | Qué es | Origen en la spec |
| --- | --- | --- |
| **RF-1 a RF-9** | Los nueve puntos del MVP, en el orden de la spec: RF-1 creación automática de la sala, RF-2 link estable, RF-3 tabla, RF-4 cabecera, RF-5 frescura y reconexión, RF-6 orden, RF-7 colores, RF-8 sala inactiva, RF-9 formatos e interfaz | «Funcionalidades de la web → MVP» |
| **AP-1 a AP-6** | Las seis mejoras pendientes de la app de Python | «Mejoras pendientes de la app» |
| **PU** | Protocolo UDP: campos, rangos, `ack` | «Protocolo UDP» |
| **RB-01 a RB-24** | Las reglas del backend, en el orden de la tabla: 01 Receptor UDP, 02 Acks, 03 Salas, 04 Índices, 05 Código duplicado, 06 Emisor, 07 Orden, 08 Partes, 09 Plantel, 10 Reinicio de sala, 11 Tipos no soportados, 12 Clasificador, 13 Vueltas, 14 Gaps, 15 Publicación, 16 Estados de la sala, 17 Limpieza, 18 Espectadores, 19 IP del emisor, 20 IP del navegador, 21 Sala inactiva y, en V2, 22 Ritmo, 23 Vueltas hacia el navegador, 24 Datos de carrera | «Reglas del backend» |
| **RC** | Contrato hacia el navegador (`EstadoSala`, REST, reintentos) | «Contrato hacia el navegador» |
| **RNF-1 a RNF-9** | Latencia, Carga, Memoria, Robustez, Red, HTTPS, Versiones, Diagnóstico, Seguridad | «Requisitos no funcionales» |

## 1. Alcance

- **Entra:** backend completo del MVP, frontend de la sala (una sola pantalla), las seis mejoras de la app de Python (AP-1 a AP-6) y el despliegue.
- **No entra (V2):** PIN, tiempo restante, entrada por la ruta principal, mapa, sectores, detalle por piloto, exportar y todo lo demás de la lista V2.
- **Versiones:** Java 21 y Spring Boot 4.x, empaquetado como jar. Los nombres de los starters y los paquetes de Jackson 3 son los de la 4.x; el `pom.xml` lo genera Spring Initializr con Spring Web, WebSocket y Validation.
- **No se toca:** el formato de los paquetes UDP (C6). La app de Python solo cambia por AP-1 a AP-6.

## 2. Módulos

Un solo módulo Maven (C2). Los paquetes agrupan por responsabilidad y cada clase responde a una fila de «Reglas del backend» (C3). Las interfaces solo existen donde hay 2 o más implementaciones.

### 2.1 Backend (paquete raíz `ac.livetiming`)

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `recepcion` | `ReceptorUdp` | Hilo propio con `DatagramSocket` en el puerto configurable (9600 por defecto, 0 en los tests) y buffer de 2048 bytes. Aplica el límite por IP, descarta lo que no empieza con `{` y los de 2048 bytes, y entrega el texto al parser. No toca las salas. | RB-01, RNF-5 |
| | `ParserPaquetes` | Convierte el JSON en `PaqueteSesion` o `PaqueteTiming`. Valida campos obligatorios, formato y rangos. Un auto fuera de rango se descarta solo a él. | RB-01, PU |
| | `LimitadorVentana` | Contadores por clave (IP, emisor, IP del navegador) en ventanas de 1 s o 1 min. Se usa en tres lugares con distintos topes. | RB-01, RB-17, RNF-9 |
| | `EmisorAcks` | Envía el `ack` por el mismo socket. Solo envía: no decide. Máximo uno por segundo por (`sala`, `emisor`). | RB-02, PU |
| `salas` | `ProcesadorPaquetes` | **Único hilo escritor.** Consume la cola de eventos de 10 000 lugares y aplica cada evento. | RB-03, RB-02 |
| | `Evento` (`sealed`) con `PaqueteRecibido` y `Tick` | La cola recibe paquetes y el comando interno `Tick`. Con la cola al 80 % se descartan los `timing`; el resto nunca. | RB-03 |
| | `RegistroSalas` | Índice interno por clave y por código. Aplica el máximo de 200 salas, 5 por IP del emisor, el código duplicado y el tope de 12 horas. | RB-03, RB-04, RB-05 |
| | `Sala` | Estado de una sala: cabecera, emisor activo, plantel, orden de `sesion` y `timing`, partes, reinicio y tipos no soportados. | RB-06 a RB-11, RB-19 |
| | `Clasificador` | Orden y visibilidad según el tipo de sesión. | RB-12, RF-3, RF-6 |
| | `HistorialVueltas` | Detección de vueltas, línea base, duplicados y tope de 200 vueltas. | RB-13 |
| | `CalculadorGaps` | Mini-sectores, cruces interpolados, gap, intervalo y doblados. | RB-14, RF-3 |
| | `Ritmo` (V2) | Mediana de referencia, qué vueltas cuentan y promedio. | RB-22 |
| | `DatosCarrera` y `Largada` (V2) | Paradas, velocidad máxima, posible incidente y referencia de cada auto, y si la sala vio la largada. | RB-24 |
| `publicacion` | `PublicadorEstado` | En cada `Tick` recibe la foto de cada sala, que arma `Sala`, y la deja en un mapa de solo lectura. Por STOMP envía las que difieren de la anterior. | RB-15, RB-16, RC, RNF-1 |
| | `EstadoSala` y `AutoEstado` (`record`) | Foto inmutable que ven REST y STOMP. | RC, C5, C8 |
| | `ControladorEstado` | `GET /api/salas/{código}/estado`. Lee el mapa de fotos; nunca lee `Sala`. El límite de 60 pedidos por minuto se suma en la rama 8. | RB-15, RB-21, RC |
| | `VueltasSala` (`record`, V2) | Copia inmutable de las vueltas de una sala, que lee REST en `/vueltas`. | RB-23, C5, C8 |
| | `ControlEspectadores` | Cuenta suscripciones STOMP por sala y rechaza la cuarta. | RB-18 |
| `soporte` | `ContadoresDiagnostico` | Contadores atómicos y un resumen en el log cada 60 s. | RNF-8, C7 |
| | `ConfiguracionReloj` | Expone el `Clock` como único origen del tiempo. | C11 |
| | `ConfiguracionWebSocket` | STOMP en `/ws` con broker simple en memoria y el interceptor de suscripciones y envíos. | RNF-6 |

Notas de la tabla:
- El **código de sala** es una cadena de 16 caracteres hexadecimales: los primeros de la clave de 32. Ninguna clase fuera de `Sala` y `RegistroSalas` conoce la clave completa; el log usa solo el código (C8).
- La clase `Tick` es un solo comando cada 250 ms que hace tres cosas, en este orden: calcula el estado de cada sala (`activa`, `sin_datos`, `finalizada`), borra las vencidas y arma y publica las fotos (RB-15, RB-16, RB-17).

### 2.2 Frontend Angular (`frontend/`)

| Módulo | Contenido | Cubre |
| --- | --- | --- |
| `servicio-sala` | Una sola clase con *signals* y RxJS: pide REST, se suscribe a STOMP si la sala existe, refresca por REST cada 10 s y, con la sala inactiva o sin conexión, reintenta cada 3 s y luego cada 10 s (después de un minuto). Mapea el rechazo de la cuarta suscripción a «sala llena». | RF-5, RF-8, RC, RB-18 |
| `pantalla-sala` | Cabecera (pista, layout, tipo, estado de la sala y «sin datos hace N s») y tabla. Los desconectados van atenuados al final. | RF-3, RF-4, RF-5, RF-6 |
| `servicio-vueltas` (V2) | Pide `/vueltas`, vuelve a pedir cuando cambia la versión y reintenta. | Rama 12: RF-8, RF-11 |
| `panel-piloto` (V2) | Panel de un piloto: mediana, lista de vueltas y comparación. | Rama 12: RF-4 a RF-10, RF-13, RF-18 |
| `grafico-ritmo` y `grafico` (V2) | Gráfico en SVG y sus funciones puras. | Rama 12: RF-12 a RF-17 |
| `descarga` y `exportar` (V2) | Botones de descarga y funciones puras que arman CSV y JSON. | Rama 12: RF-19 a RF-26 |
| `seguimiento` y `servicio-seguimiento` (V2) | A quién se sigue, sus vecinos y el estado del seguimiento: dirección, cortes y reinicios. | Rama 13: RF-1 a RF-10, RF-24, RF-25 |
| `tendencia` (V2) | Funciones puras de la medición por vuelta. | Rama 13: RF-11 a RF-17 |
| `barra-seguimiento` (V2) | Arriba de la tabla: seguido, vecinos y aviso. | Rama 13: RF-2, RF-3, RF-8, RF-11 |
| `eventos` y `feed-eventos` (V2) | Funciones puras que detectan los eventos y la lista que los muestra. | Rama 13: RF-18 a RF-23, RF-26 |
| `barra-pista` (V2) | Arriba de la tabla en carrera: los autos en pista según su lugar en la vuelta. | Rama 14: RF-15 a RF-18 |
| `formatos` | Funciones puras: tiempo `m:ss.mmm`, gap con un decimal, `—` para `null`, `+N vueltas`. | RF-9 |
| `marcas-vuelta` | Violeta (`mejorGlobal`) y verde (`mejorPersonal`) con un marcador además del color. | RF-7 |
| `textos` | Todos los textos de la interfaz en un solo archivo, en español. | RF-9, C13 |

El nombre de piloto y de auto se muestra siempre con interpolación de texto, nunca como HTML (RC).

### 2.3 App de Python (`AppPython/apps/python/LiveTiming/`)

Sin módulos nuevos. Solo cambian los existentes:

| Cambio | Módulo | Cubre |
| --- | --- | --- |
| Reintentar abrir el socket si falla el DNS o la red | `lt/emisor.py`, `LiveTiming.py`, `lt/ventana.py` | AP-1 |
| Clave en `%APPDATA%\LiveTiming\sala.txt` | `lt/config.py`, `lt/ventana.py` | AP-2, RF-2 |
| Validar el origen y el formato de los acks | `lt/emisor.py` | AP-3 |
| Entregar con `diagnostico=0` y el host real | `config.ini` | AP-4 |
| Código del link de 16 caracteres | `lt/config.py`, `lt/ventana.py` | AP-5, RF-2 |
| Validar la clave al arrancar | `lt/config.py` | AP-6 |

## 3. Modelo de datos (solo en memoria, C4)

Nada se persiste. Todo vive en el heap y se pierde al reiniciar.

### 3.1 Estado mutable (solo lo toca el hilo escritor, C5)

**`Sala`**

| Campo | Tipo | Notas |
| --- | --- | --- |
| `clave` | texto de 32 hex | Nunca sale de `Sala` y `RegistroSalas` |
| `codigo` | texto de 16 hex | Primeros 16 caracteres de la clave |
| `creadaEn`, `ultimoPaqueteEn` | `Instant` | Del `Clock`. De `ultimoPaqueteEn` salen `activa`, `sin_datos`, `finalizada` y el borrado |
| `emisorActivo`, `ultimoPaqueteEmisorEn`, `ipEmisor` | texto, `Instant`, texto | El emisor activo y su IP. Se borra con la sala |
| `pista`, `layout`, `servidor`, `tipo` | texto, texto, texto, entero | De `sesion`. `tipo` -1 hasta confirmarse |
| `ultimoSeqSesion` | entero | Para descartar `sesion` viejos |
| `plantel` | mapa `i` → `Auto` | Hasta 64 autos |
| `rondaSesion` | estado de partes | Qué partes llegaron del envío actual |

**`Auto`**

| Campo | Tipo | Notas |
| --- | --- | --- |
| `i`, `piloto`, `auto`, `equipo` | entero y textos | De `sesion` |
| `ultimoTs` | entero | `ts` del último `timing` aplicado a este auto |
| `ultimoTiming` | valores crudos | `pos`, `posVivo`, `vueltas`, `spline`, `vel`, `actual`, `ultima`, `mejor`, `boxes`, `conectado`. `x` y `z` se leen pero no se usan en el MVP |
| `actualizadoEn` | `Instant` del `Clock` | Para marcar `viejo` si pasan más de 1,5 s |
| `vueltas` | lista de `Vuelta`, máximo 200 | `numero`, `tiempo` y `ts` |
| `cruces` | dos arreglos de 100 cruces, la muestra anterior y el último borde | El último cruce de cada borde y el de la vuelta anterior, con vuelta e instante |
| `referencias` | `vueltas` contadas, última `ultima` mayor que 0, lo pendiente y la baja sin confirmar | Detectar vueltas sin inventar tiempos (RB-13) |

### 3.2 Foto inmutable (lo único que ven los demás hilos, C5 y C8)

Todos son `record`. Reproducen el contrato RC y no contienen clave, PIN ni IP.

- **`EstadoSala`:** `codigo`, `estado` (`activa`, `sin_datos`, `finalizada`, `inactiva`), `sinDatosMs`, `pista`, `layout`, `tipo`, `autos`.
- **`AutoEstado`:** `i`, `posicion`, `piloto`, `auto`, `vueltas`, `ultima`, `mejor`, `gapLider`, `intervalo`, `vueltasDoblado`, `estado` (`en_pista`, `boxes`, `desconectado`), `viejo`, `mejorGlobal`, `mejorPersonal`.
- El mapa de lectura `codigo → EstadoSala` lo reemplaza solo el hilo escritor; REST y STOMP solo leen.

### 3.3 Contadores (atómicos, no pertenecen a una sala)

- Por IP y por emisor: paquetes por segundo. Por IP del navegador: pedidos por minuto.
- Por sala: conjunto de sesiones STOMP suscritas (RB-18).
- Diagnóstico: recibidos, aceptados, inválidos, autos descartados, sala desconocida, `sesion` obsoletos, `timing` viejos, descartados por cola, autos fuera del plantel, limitados por IP y por emisor, salas rechazadas, códigos duplicados, emisores duplicados, tipos no soportados, rondas incompletas, errores de `ack`, de publicación y del hilo escritor, pedidos REST limitados, espectadores y suscripciones rechazados (RNF-8).

### 3.4 Flujo de un paquete

1. `ReceptorUdp` lee el datagrama, aplica el límite por IP y llama a `ParserPaquetes`.
2. Si el parser lo acepta, el receptor aplica el límite por emisor y lo encola como `PaqueteRecibido`, con la dirección de origen.
3. `ProcesadorPaquetes` lo aplica: crea o actualiza la sala, valida el orden, el emisor y el tipo.
4. Si lo aceptó, le pide el ack a `EmisorAcks`. Si lo rechazó, solo cuenta.
5. Cada 250 ms el `Tick` arma la foto de cada sala y envía por STOMP las que difieren de la anterior.

## 4. Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D1 | **Un hilo escritor con una cola acotada** para todo, incluido el `Tick`. | El estado de las salas no necesita locks y es fácil de razonar y probar. Un junior no tiene que pensar en carreras de datos. C5. | Un lock por sala, o un actor por sala. Más piezas y más riesgo para 800 paquetes por segundo. | RB-03, C5 |
| D2 | **`DatagramSocket` con un hilo propio** para el receptor UDP. | Es la API del JDK, no suma dependencias y la lógica del receptor es mínima (C1). | Netty o Spring Integration UDP. Dependencias fuera de la lista. | RB-01 |
| D3 | **Jackson**, que ya viene con Spring Boot web, para el parser. En Spring Boot 4.x es Jackson 3 (paquetes `tools.jackson...`). | Cero dependencias nuevas y rechaza JSON mal formado. Se valida a mano lo que la spec pide. | Parser escrito a mano. Más código propio, más bugs y sin beneficio. | PU, RB-01 |
| D4 | **El `Tick` publica las fotos** desde el hilo escritor. | Solo ese hilo puede leer `Sala` sin locks. Publicar desde otro hilo obligaría a sincronizar. | Un `@Scheduled` aparte que lea las salas. Rompe C5. | RB-15, RB-16 |
| D5 | **REST lee un mapa de fotos**, no las salas. | El controlador nunca ve estado mutable ni la clave (C8). | Que el controlador consulte `RegistroSalas` directo. Rompe C5 y C8. | RB-15, RC |
| D6 | **Comparar la foto nueva con la última publicada**, sin contar `sinDatosMs`, y publicar si difiere, o cada 1 s mientras está en `sin_datos`. REST lee la foto de cada `Tick`, se publique o no. | Cubre los cambios que no trae ningún paquete (`viejo`, estado de la sala) sin llevar un contador de versión. | Un campo `version` en `Sala`: no ve el paso del tiempo. | RB-15, RB-16, RNF-2 |
| D7 | **Límites hechos a mano** (ventana fija de 1 s o 1 min, por clave). El propio limitador borra las claves vencidas cuando pasó 1 minuto desde la última limpieza, con el tiempo del `Clock`. | La constitución no permite librerías de rate limit (C1), y la regla es simple. Limpiar dentro del limitador no depende del `Tick`, que llega en la rama 7, y es determinista con `RelojFalso`. | Bucket4j o Resilience4j. Limpiar desde el `Tick`: ataría el receptor al hilo escritor. | RB-01, RB-17, RNF-9 |
| D8 | **Contar espectadores en la suscripción STOMP**, por código, con un interceptor, y liberar el lugar al cancelar o al desconectarse. | La regla es por sala, y el código solo se conoce al suscribirse. REST no cuenta. | Contar al abrir el WebSocket, antes de saber a qué sala va. | RB-18 |
| D9 | **Broker STOMP simple en memoria.** | Un solo servidor y, como máximo, 3 espectadores por sala. | RabbitMQ u otro broker externo. Rompe C2. | RB-15, RNF-2 |
| D10 | **Los gaps se calculan al armar la foto**, no en cada paquete. | Se calculan una sola vez cada 250 ms y no por cada `timing`. | Recalcular en cada paquete. Cuatro veces más trabajo para el mismo resultado visible. | RB-14 |
| D11 | **Mini-sectores en arreglos de 100 instantes** por auto. | Memoria fija y acceso directo por índice. | Mapas por sector. Más memoria y más objetos para el mismo dato. | RB-14, RNF-3 |
| D12 | **El estado de la sala se deriva** de `ultimoPaqueteEn` y del `Clock`; no se guarda. | No hay que mantener dos fuentes de verdad, y en los tests basta mover el reloj. | Guardar el estado y actualizarlo con timers. | RB-16, C11 |
| D13 | **El `Evento` es una `sealed interface`** con `PaqueteRecibido` y `Tick`. | Cumple C3: dos implementaciones reales. El compilador exige cubrir ambos casos. | Una sola clase con un campo «tipo». Pierde el chequeo del compilador. | RB-03 |
| D14 | **Angular con *signals* y un solo servicio** de sala. | La pantalla tiene un solo flujo de datos. | NgRx. Dependencia fuera de lista y demasiado para esta pantalla. | RF-3, RF-5, C1 |
| D15 | **Cliente `@stomp/stompjs`** para el navegador. | Es lo que la constitución lista y el backend ya habla STOMP. | SSE o WebSocket plano. Simplifican el cliente pero obligan a rehacer el contrato de la spec. | RC |
| D16 | **Caddy sirve el frontend compilado y reenvía `/api` y `/ws`** al backend. | Es lo que fija la spec; sin CORS y con `wss`. | Que Spring sirva los estáticos: un solo artefacto, pero ata el despliegue del frontend al del backend. | RNF-6 |
| D17 | **La app de Python hace el reintento del socket dentro del tick,** sin hilos, a los 5, 10, 20 y 40 s, y después para. | No agrega concurrencia dentro del juego. El DNS bloquea, así que el tope deja las trabas al arranque de la sesión. | Un hilo de reconexión, o reintentar sin fin. | AP-1, C14 |
| D18 | **Un solo hilo para los mensajes entrantes del WebSocket.** | Por ese canal solo pasan conexiones, suscripciones, desconexiones y heartbeats. El rechazo sigue saliendo como trama `ERROR`. Probado con 3000 clientes que se suscriben y se van: con el pool por defecto quedaban huérfanas; con un hilo, ninguna. | `setPreserveReceiveOrder(true)`: ordena igual, pero el rechazo del interceptor ya no manda la trama `ERROR`, y de ella depende `sala_llena`. | RB-15, RB-18 |

## 5. Estrategia de tests

### 5.1 Principios

- Reloj falso mutable (`Clock` de prueba que se adelanta a mano). Los tests llaman al `Tick` directamente. No hay `sleep` ni `Instant.now()` (C11).
- La lógica de salas se prueba como clases comunes, sin Spring. `@SpringBootTest` solo para la configuración, REST y STOMP.
- Los datagramas de prueba son reales: se generan con `tests/correr_app.py` y se guardan en `src/test/resources/datagramas/` (C6).
- Los valores de la spec se prueban con su valor exacto: 1,5 s, 3 s, 2 minutos, 10 minutos, 3 espectadores, 5 salas por IP, 200 salas, 200 y 60 paquetes por segundo, 200 vueltas, 12 horas.

### 5.2 Capas

| Capa | Qué prueba | Herramienta |
| --- | --- | --- |
| Unitaria backend | `ParserPaquetes`, `Sala`, `Clasificador`, `HistorialVueltas`, `CalculadorGaps`, `LimitadorVentana`, `ProcesadorPaquetes` | JUnit 5, AssertJ y Mockito (vienen con los starters de test) |
| Contrato | Los datagramas reales entran por parser y procesador y producen el estado esperado | JUnit 5 + fixtures |
| Web backend | `ControladorEstado` (200, 400, 429), `EstadoSala` sin la clave y STOMP con 3 y 4 espectadores | `@WebMvcTest`, `@SpringBootTest` |
| Reglas de la constitución | Búsquedas en el código fuente: C4 (sin persistencia), C5 (sin `synchronized` ni `Lock`), C11 (sin `Thread.sleep` ni `Instant.now()`), sin dependencias fuera de lista | Un test JUnit que recorre archivos; sin ArchUnit |
| Frontend | Servicio de sala (reconexión, reintentos 3 s y 10 s, «sala llena»), `formatos`, `marcas-vuelta`, orden de la tabla | `ng test --watch=false` y dobles de REST y STOMP |
| App de Python | Sintaxis 3.3, y la app real contra el listener con el `ac` falso | `check_py33.py` y revisión del resumen del listener |
| Manual | Latencia de punta a punta y prueba dentro del juego | Lista de pasos, ver 5.4 |

### 5.3 Matriz: regla → tests

Los nombres son los que se buscarán al revisar C9.

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-01 | `descartaLoQueNoEmpiezaConLlave`, `descartaDatagramaDe2048Bytes`, `limitaADoscientosPaquetesPorSegundoPorIp`, `limitaASesentaPorSegundoPorEmisor`, `exigeTSalaEmisorYSeq`, `escuchaEnElPuerto9600ConBufferDe2048`, `recibeUnDatagramaPorLoopback` |
| RB-02 | `informaAceptadoORechazado`, `respondeAckSoloAPaquetesAceptados`, `noRespondeAckSiRechazaPorLimite`, `noRespondeAckAlTipoNoSoportado`, `maximoUnAckPorSegundoPorSalaYEmisor`, `elAckSaleDelPuertoDelReceptor`, `unFalloAlEnviarElAckSeCuentaYNoCortaElHilo` |
| RB-03 | `creaSalaSoloConSesionDeClaveNueva`, `ignoraTimingDeClaveDesconocida`, `rechazaSalaNumeroDoscientosUno`, `rechazaSalaSextaDeLaMismaIp`, `descartaTimingConLaColaAl80PorCiento`, `nuncaDescartaSesionNiComandos`, `cierraLaSalaALas12Horas` |
| RB-04 | `indexaPorClaveYPorCodigo`, `claveCompletaNoApareceEnElLog` |
| RB-05 | `rechazaClaveNuevaConCodigoExistente` |
| RB-06 | `descartaEmisorNuevoSiElActivoEnvioHace5Segundos`, `reemplazaEmisorCallado`, `unTimingTambienReemplazaAlEmisorCallado`, `unPaqueteRechazadoNoRenuevaAlEmisor`, `reemplazoBorraTsYCrucesPeroConservaVueltas` |
| RB-07 | `descartaTimingMasViejoPorAuto`, `toleraDesordenChicoConMismoTs`, `descartaSesionConSeqMenorOIgual`, `aceptaLaParteCeroDespuesDeLaUno` |
| RB-08 | `aplicaCadaParteAlLlegar`, `reinicioSeEvaluaConLaPrimeraParteDeLaRonda` |
| RB-09 | `upsertPorIndice`, `borraPilotoSoloTrasRondaCompleta`, `rondaIncompletaNoBorra`, `cambioDePilotoReiniciaHistorialDelAuto`, `nombreVacioConservaElHistorial`, `unNullPisaElDatoAnterior`, `ignoraTimingDeAutoFueraDelPlantel` |
| RB-10 | `reiniciaPorCambioDePista`, `reiniciaPorCambioDeLayout`, `reiniciaPorCambioDeServidor`, `reiniciaPorCambioDeTipoEntreValidos`, `reiniciaAunquePasePorMenosUnoOServidorVacio`, `noReiniciaDeMenosUnoATipoReal`, `noReiniciaDeServidorVacioAServidor`, `reinicioConservaCodigoYClave` |
| RB-11 | `rechazaTipoTresASeis`, `rechazaTipoFueraDeRango`, `tipoNoSoportadoPausaLosTiming` |
| RB-12 | `carreraOrdenaPorPosVivo`, `sinPosVivoVaAlFinalPorIndice`, `numeraSinHuecos`, `practicaOrdenaPorMejorMayorACero`, `sinVueltaVaAlFinalPorIndice`, `empateLoGanaQuienMarcoPrimero`, `laHoraDelMejorSobreviveAlReemplazoDelEmisor`, `cambioDePilotoBorraLaHoraDelMejor`, `sinTipoConfirmadoOrdenaPorPosVivo`, `tipoMenosUnoMantieneElUltimoTipoConfirmado`, `desconectadoVaAlFinalConEstado`, `desconectadoSinNombreSeMuestraConElUltimo`, `ocultaSlotsSinPiloto`, `estadoBoxesOEnPista` |
| RB-13 | `registraVueltaCuandoSubeVueltasYCambiaUltima`, `aceptaElOrdenInversoDeLasDosSenales`, `descartaUltimaSinSubidaPasados2Segundos`, `primerTimingEsLineaBase`, `datoNuloOCeroNoCambiaLaReferencia`, `registraSinTiempoTrasDosSegundos`, `subidaConUnaPendienteLaCierraSinTiempo`, `noDuplicaPorAutoYNumero`, `saltoDejaLasIntermediasSinTiempo`, `bajaAisladaSeIgnora`, `bajaRepetidaNoConfirma`, `bajaConfirmadaReiniciaHistorialYCruces`, `cambioDePilotoReiniciaLaLineaBase`, `guardaComoMaximo200Vueltas` |
| RB-14 | `gapEnCarreraPorMiniSectores`, `intervaloContraLaFilaAnterior`, `interpolaConElTsDeLaApp`, `retrocesoDelSplineNoRegistraCruces`, `saltoDeMasDeUnDecimoNoRegistraCruces`, `muestraSinDatoOBajaAisladaNoRegistraCruces`, `borrarLosCrucesDejaElGapSinDato`, `desconectadoYResultadoNegativoSinDato`, `doblado`, `antesDeLaLargadaGapsVacios`, `practicaYQualyUsanDiferenciaDeMejor`, `sinTipoConfirmadoNoHayGaps` |
| RB-15 | `publicaSoloSiCambioLaFoto`, `publicaEnElTickDe250ms`, `publicaCadaSegundoMientrasEstaSinDatos`, `laFotoSeActualizaEnElTickSiguienteAUnPaquete`, `unFalloAlPublicarSeCuentaYNoCortaElHilo`, `marcaViejoElAutoSinActualizarHaceMasDe1500ms`, `restYStompEntreganLaMismaFoto`, `publicaPorStompEnElTopicDeLaSala`, `rechazaEnviosDeUnCliente`, `procesaLaEntradaDelWebSocketConUnSoloHilo`, `soloPermiteSuscribirseAUnCodigoExacto`, `marcaMejorGlobalYPersonal`, `ultimaYMejorSalenDelJuego`, `cambioDePilotoNoPublicaDatosDelAnterior` |
| RB-16 | `activaMenosDe3Segundos`, `sinDatosEntre3SegundosY2Minutos`, `finalizadaEntre2Y10Minutos`, `paqueteAceptadoVuelveAActivaSinReiniciar`, `salaFinalizadaConservaSuCodigo` |
| RB-17 | `limitaA60PedidosPorMinutoPorIp`, `cuentaTambienLosPedidosInvalidos`, `borraLaSalaALos10Minutos`, `publicaInactivaAlBorrar`, `publicaInactivaAlCerrarPorDoceHoras`, `paqueteTrasDiezMinutosCreaSalaNueva` |
| RB-18 | `aceptaTresEspectadores`, `rechazaElCuarto`, `restNoCuenta`, `liberaElLugarAlDesconectar`, `liberaElLugarAlCancelar`, `reinicioConservaEspectadores`, `cuentaPorCodigoSinSala`, `rechazaUnaSegundaSuscripcionDeLaMismaConexion`, `nuncaPasaDeTresConSuscripcionesSimultaneas`, `mandaHeartbeatsCada10Segundos` |
| RB-19 | `guardaLaIpDelUltimoPaqueteAceptado` |
| RB-20 | `tomaXForwardedForSoloDesdeElProxyLocal`, `usaElUltimoValorDeXForwardedFor`, `sinXForwardedForValidoUsaLaConexion` |
| RB-21 | `codigoSinSalaRespondeInactivaConHttp200` |
| RC | `codigoInvalidoDa400`, `estadoSalaNoIncluyeClaveNiPinNiIp`, `laIpNoApareceEnLaFoto`, `laFotoNoContieneLaClaveNiLaIp`, `contratoDeEstadoSalaCoincideConLaSpec` |
| PU | `parseaDatagramasRealesDeSesion`, `parseaDatagramasRealesDeTiming`, `descartaAutoFueraDeRangoSinTirarElPaquete` |

### 5.4 Qué no se automatiza (se hace a mano y se anota el resultado)

- **Latencia de punta a punta** (RNF-1): con `correr_app.py` y un navegador, se compara el instante de un cambio en el simulador con el de la pantalla. La parte verificable por test es que la foto se publica a más tardar 250 ms después de aplicar un paquete.
- **Prueba dentro de AC** de las mejoras AP-1 a AP-3, AP-5 y AP-6.
- **Carga de 100 salas** (RNF-2): con el simulador continuo, varias instancias de `correr_app.py` y claves distintas.
- **Despliegue real:** UDP 9600 abierto, `wss` y Caddy.

## 6. Trazabilidad: requisito → módulo → test

| Requisito | Módulos | Tests |
| --- | --- | --- |
| RF-1 Creación automática de la sala | `RegistroSalas`, `Sala` | RB-03, RB-05 |
| RF-2 Link estable | App (`lt/config.py`), `RegistroSalas` | AP-2 y AP-5 en juego; RB-04 y RB-05 |
| RF-3 Tabla | `Clasificador`, `CalculadorGaps`, `AutoEstado`, `pantalla-sala` | RB-12, RB-14, RC; tabla del frontend |
| RF-4 Cabecera | `EstadoSala`, `pantalla-sala` | RC; cabecera del frontend |
| RF-5 Frescura y reconexión | `PublicadorEstado`, `servicio-sala` | RB-15, RB-16; servicio de sala |
| RF-6 Orden | `Clasificador`, `pantalla-sala` | RB-12 |
| RF-7 Colores | `PublicadorEstado` (`mejorGlobal`, `mejorPersonal`), `marcas-vuelta` | RB-12, RC; `marcas-vuelta` |
| RF-8 Sala inactiva | `ControladorEstado`, `servicio-sala` | RB-21; reintentos del servicio |
| RF-9 Formatos e interfaz | `formatos`, `textos` | `formatos` |
| AP-1 a AP-6 | App de Python | `unittest`, `check_py33.py` y prueba en el juego |
| PU | `ParserPaquetes`, `EmisorAcks` | PU |
| RNF-1 Latencia | `PublicadorEstado`, `Tick` | RB-15 y prueba manual |
| RNF-2 Carga | `ProcesadorPaquetes` | Prueba manual de carga |
| RNF-3 Memoria | `Sala`, `Auto` | RB-03, RB-13 |
| RNF-4 Robustez | `RegistroSalas`, `servicio-sala` | RB-16 y RB-17; reconexión del servicio |
| RNF-5 a RNF-7 Red, HTTPS y versiones | Caddy, `pom.xml`, `package.json` | Prueba manual de despliegue; test de dependencias |
| RNF-8 Diagnóstico | `ContadoresDiagnostico` | Un test por contador, dentro de la regla que lo incrementa |
| RNF-9 Seguridad | `ParserPaquetes`, `LimitadorVentana`, `EstadoSala` | RB-01, RB-17, RC |

## 7. Orden de implementación

Cada paso es una rama `feature/...` creada desde `developer` y se integra con PR (C15). Cada rama termina con sus tests en verde (C12).

| # | Rama | Qué entrega | Cubre |
| --- | --- | --- | --- |
| 1 | `feature/esqueleto-backend` | Proyecto Maven, `Clock`, test de reglas de la constitución | C1 a C5, C11 |
| 2 | `feature/parser-paquetes` | Fixtures reales, `ParserPaquetes`, `ReceptorUdp` sin salas | PU, RB-01 |
| 3 | `feature/salas-plantel` | `ProcesadorPaquetes`, `RegistroSalas`, `Sala`, orden, partes, plantel, emisor, reinicio y tipos | RF-1, RB-03 a RB-11, RB-19 |
| 4 | `feature/clasificador` | `Clasificador` | RF-3, RF-6, RB-12 |
| 5 | `feature/vueltas` | `HistorialVueltas` | RB-13 |
| 6 | `feature/gaps-carrera` | `CalculadorGaps` | RB-14 |
| 7 | `feature/publicacion-rest-stomp` | `Tick`, `PublicadorEstado`, `EstadoSala`, `ControladorEstado`, acks | RB-02, RB-15 a RB-17, RB-21, RC |
| 8 | `feature/limites-y-diagnostico` | `LimitadorVentana`, espectadores, IP del navegador y contadores | RB-01, RB-18, RB-20, RNF-8 |
| 9 | `feature/frontend-sala` | Servicio, pantalla, formatos y marcas | RF-3 a RF-9 |
| 10 | `feature/app-python-mejoras` | AP-1 a AP-3, AP-5 y AP-6 | RF-2, AP-1 a AP-3, AP-5, AP-6 |
| 11 | `feature/despliegue` (al final, después de V2) | Caddy, `wss` y prueba de carga manual | RNF-1 a RNF-7 |

**V2.** Las ramas 12 a 19 se hacen en orden, antes de la 11. Su alcance está en el [índice](task.md); las decisiones de cada una se cierran en su spec y su plan.

## 8. Puntos cerrados antes de empezar

1. **`ReceptorUdp` sin test automático con socket.** Se respeta C11 tal como está. La lógica del receptor es mínima y se cubre con el parser, el limitador y la prueba manual con `correr_app.py`.
2. **El índice por clave lo usa el hilo escritor.** La spec se corrigió en la fila «Índices».
3. **`ack` de V2.** El plan no incluye el PIN; el formato del ack queda abierto a un campo nuevo.
4. **Numeración de la constitución.** El principio 15 (Git) pasó después del 14.
5. **Pendiente de aprobación:** que `listener.py` devuelva un código de salida para poder automatizar C12 en Python. Está en `docs/task.md` como la última tarea y no bloquea nada.

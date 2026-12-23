# Plan: Publicación por REST y STOMP, y acks

**Rama:** `feature/publicacion-rest-stomp`  
**Depende de:** [03](../03-salas-plantel/), [04](../04-clasificador/), [05](../05-vueltas/), [06](../06-gaps-carrera/)  
**Tareas:** T-62 a T-74  
**Cubre:** RF: RF-4, RF-5, RF-7, RF-8 · otros: RB-02, RB-15, RB-16, RB-17 (borrado), RB-21, RC, RNF-1, PU (ack)  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `recepcion` | `EmisorAcks` | Envía el `ack` por el mismo socket. Solo envía: no decide. Máximo uno por segundo por emisor. | RB-02, PU |
| `salas` | `Sala` | Arma su propia foto `EstadoSala` y deriva su estado, así su contenido mutable no sale del paquete. | RB-15, RB-16, C5 |
| `publicacion` | `PublicadorEstado` | En cada `Tick` recibe la foto de cada sala, la deja para REST y envía por STOMP las que cambiaron. | RB-15, RB-16, RB-21, RC, RNF-1 |
| `publicacion` | `EstadoSala` y `AutoEstado` (`record`) | Foto inmutable que ven REST y STOMP. | RC, C5, C8 |
| `publicacion` | `ControladorEstado` | `GET /api/salas/{código}/estado`. Lee el mapa de fotos; nunca lee `Sala`. | RB-15, RB-21, RC |
| `soporte` | `ConfiguracionWebSocket` | STOMP en `/ws` con broker simple en memoria, y el interceptor que rechaza envíos de clientes y suscripciones que no sean a un código exacto. El tope de espectadores es de la rama 8. | RB-15, RNF-6 |

## Modelo de datos

### Foto inmutable

Todos son `record`. Reproducen el contrato RC y no contienen clave, PIN ni IP.

- **`EstadoSala`:** `codigo`, `estado` (`activa`, `sin_datos`, `finalizada`, `inactiva`), `sinDatosMs`, `pista`, `layout`, `tipo`, `autos`.
- **`AutoEstado`:** `i`, `posicion`, `piloto`, `auto`, `vueltas`, `ultima`, `mejor`, `gapLider`, `intervalo`, `vueltasDoblado`, `estado` (`en_pista`, `boxes`, `desconectado`), `viejo`, `mejorGlobal`, `mejorPersonal`.
- El mapa de lectura `codigo → EstadoSala` lo reemplaza solo el hilo escritor; REST y STOMP solo leen.

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D4 | **El `Tick` publica las fotos** desde el hilo escritor. | Solo ese hilo puede leer `Sala` sin locks. Publicar desde otro hilo obligaría a sincronizar. | Un `@Scheduled` aparte que lea las salas. Rompe C5. | RB-15, RB-16 |
| D5 | **REST lee un mapa de fotos**, no las salas. | El controlador nunca ve estado mutable ni la clave (C8). | Que el controlador consulte `RegistroSalas` directo. Rompe C5 y C8. | RB-15, RC |
| D6 | **Comparar la foto nueva con la última publicada**, sin contar `sinDatosMs`, y publicar si difiere, o cada 1 s mientras está en `sin_datos`. REST lee la foto de cada `Tick`, se publique o no. | Cubre los cambios que no trae ningún paquete (`viejo`, estado de la sala) sin llevar un contador de versión. | Un campo `version` en `Sala`: no ve el paso del tiempo. | RB-15, RB-16, RNF-2 |
| D9 | **Broker STOMP simple en memoria.** | Un solo servidor y, como máximo, 3 espectadores por sala. | RabbitMQ u otro broker externo. Rompe C2. | RB-15, RNF-2 |
| D12 | **El estado de la sala se deriva** de `ultimoPaqueteEn` y del `Clock`; no se guarda. | No hay que mantener dos fuentes de verdad, y en los tests basta mover el reloj. | Guardar el estado y actualizarlo con timers. | RB-16, C11 |

## Estrategia de tests

- `@WebMvcTest` para el controlador y `@SpringBootTest` para STOMP.
- El `Tick` se llama a mano con `RelojFalso`. La tarea programada solo lo encola, con 250 ms entre uno y otro, y un test revisa ese valor (C11).

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-02 | `respondeAckSoloAPaquetesAceptados`, `noRespondeAckSiRechazaPorLimite`, `noRespondeAckAlTipoNoSoportado`, `maximoUnAckPorSegundoPorSalaYEmisor`, `elAckSaleDelPuertoDelReceptor`, `unFalloAlEnviarElAckSeCuentaYNoCortaElHilo` |
| RB-14 | `laFotoDeCarreraLlevaLosGaps` |
| RB-15 | `publicaSoloSiCambioLaFoto`, `publicaEnElTickDe250ms`, `publicaCadaSegundoMientrasEstaSinDatos`, `laFotoSeActualizaEnElTickSiguienteAUnPaquete`, `unFalloAlPublicarSeCuentaYNoCortaElHilo`, `marcaViejoElAutoSinActualizarHaceMasDe1500ms`, `restYStompEntreganLaMismaFoto`, `publicaPorStompEnElTopicDeLaSala`, `rechazaEnviosDeUnCliente`, `soloPermiteSuscribirseAUnCodigoExacto`, `marcaMejorGlobalYPersonal`, `ultimaYMejorSalenDelJuego`, `cambioDePilotoNoPublicaDatosDelAnterior` |
| RB-16 | `activaMenosDe3Segundos`, `sinDatosEntre3SegundosY2Minutos`, `finalizadaEntre2Y10Minutos`, `paqueteAceptadoVuelveAActivaSinReiniciar`, `salaFinalizadaConservaSuCodigo` |
| RB-17 | `borraLaSalaALos10Minutos`, `publicaInactivaAlBorrar`, `publicaInactivaAlCerrarPorDoceHoras`, `paqueteTrasDiezMinutosCreaSalaNueva` |
| RB-21 | `codigoSinSalaRespondeInactivaConHttp200` |
| RC | `codigoInvalidoDa400`, `estadoSalaNoIncluyeClaveNiPinNiIp`, `laIpNoApareceEnLaFoto`, `laFotoNoContieneLaClaveNiLaIp`, `contratoDeEstadoSalaCoincideConLaSpec` |

### Verificación manual

- T-74: con `correr_app.py` y los primeros 16 caracteres de la clave de `config.ini`, `curl` al endpoint devuelve `activa` con 20 autos y la ventana de la app dice Conectado.

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

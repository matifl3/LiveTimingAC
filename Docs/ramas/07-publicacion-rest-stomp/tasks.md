# Tareas: Publicación por REST y STOMP, y acks

**Rama:** `feature/publicacion-rest-stomp`  
**Depende de:** [03](../03-salas-plantel/), [04](../04-clasificador/), [05](../05-vueltas/), [06](../06-gaps-carrera/)  
**Tareas:** T-62 a T-74  
**Cubre:** RF: RF-4, RF-5, RF-7, RF-8 · otros: RB-02, RB-15, RB-16, RB-17 (borrado), RB-21, RC, RNF-1, PU (ack)  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [x] **T-62** Crear los `record` `EstadoSala` y `AutoEstado` con los campos de RC.
  *Cubre:* RC, C5, C8. *Hecho cuando:* `estadoSalaNoIncluyeClaveNiPinNiIp`, `laIpNoApareceEnLaFoto` y `contratoDeEstadoSalaCoincideConLaSpec` pasan.
- [x] **T-63** Estado derivado de la sala a partir del reloj: `activa` por debajo de 3 s, `sin_datos` desde 3 s y `finalizada` desde 2 minutos.
  *Cubre:* RF-5, RB-16. *Hecho cuando:* `activaMenosDe3Segundos`, `sinDatosEntre3SegundosY2Minutos` y `finalizadaEntre2Y10Minutos` pasan.
- [x] **T-64** Un paquete aceptado devuelve la sala a `activa` sin reiniciarla.
  *Cubre:* RB-16. *Hecho cuando:* `paqueteAceptadoVuelveAActivaSinReiniciar` y `salaFinalizadaConservaSuCodigo` pasan.
- [x] **T-65** Armar la foto desde `Sala`: cabecera (`tipo` confirmado, `pista` y `layout` con dato), `sinDatosMs`, `ultima` y `mejor` del juego con 0 como `null`, y `viejo` con más de 1500 ms o sin ningún `timing`.
  *Cubre:* RF-4, RF-5, RB-15. *Hecho cuando:* `marcaViejoElAutoSinActualizarHaceMasDe1500ms` y `ultimaYMejorSalenDelJuego` pasan.
- [x] **T-65b** Llenar `gapLider`, `intervalo` y `vueltasDoblado` de la foto con `CalculadorGaps.calcular`, sobre las filas del clasificador y con el tipo confirmado.
  *Cubre:* RF-3, RB-14. *Hecho cuando:* `laFotoDeCarreraLlevaLosGaps` pasa.
- [x] **T-65c** Descartar el último `timing` de un auto al cambiar de piloto, y comprobar con una foto armada desde una `Sala` real que no salen la clave ni la IP.
  *Cubre:* RB-09, C8. *Hecho cuando:* `cambioDePilotoNoPublicaDatosDelAnterior` y `laFotoNoContieneLaClaveNiLaIp` pasan.
- [x] **T-66** Calcular `mejorGlobal` (menor `mejor` de las filas visibles, con empates) y `mejorPersonal` (`ultima` igual a `mejor`, con dato).
  *Cubre:* RF-7. *Hecho cuando:* `marcaMejorGlobalYPersonal` pasa.
- [x] **T-67** `Tick` programado con 250 ms entre uno y otro: borrar la sala a los 10 minutos, también si antes llega un paquete, y publicar `inactiva` una vez cuando una sala con foto ya no existe.
  *Cubre:* RB-17, RB-21. *Hecho cuando:* `borraLaSalaALos10Minutos`, `paqueteTrasDiezMinutosCreaSalaNueva`, `publicaInactivaAlBorrar`, `publicaInactivaAlCerrarPorDoceHoras` y `publicaEnElTickDe250ms` pasan.
- [x] **T-68** `PublicadorEstado`: actualizar en cada `Tick` la foto que lee REST y publicar solo si difiere de la última publicada (sin `sinDatosMs`), o cada 1 s en `sin_datos`. Un error se cuenta como `errores_publicacion`.
  *Cubre:* RB-15, RNF-2. *Hecho cuando:* `publicaSoloSiCambioLaFoto`, `publicaCadaSegundoMientrasEstaSinDatos`, `laFotoSeActualizaEnElTickSiguienteAUnPaquete` y `unFalloAlPublicarSeCuentaYNoCortaElHilo` pasan.
- [x] **T-69** Configurar STOMP en `/ws` (sin SockJS, mismo origen) con broker simple y publicar en `/topic/sala/{código}`.
  *Cubre:* RB-15, RNF-6. *Hecho cuando:* `publicaPorStompEnElTopicDeLaSala` pasa.
- [x] **T-69b** Interceptor: rechazar los envíos de clientes y las suscripciones que no sean a `/topic/sala/` con 16 caracteres `0-9a-f`.
  *Cubre:* RB-15, RNF-9. *Hecho cuando:* `rechazaEnviosDeUnCliente` y `soloPermiteSuscribirseAUnCodigoExacto` pasan.
- [x] **T-70** Mapa de fotos de solo lectura y `GET /api/salas/{código}/estado` con 200. Sin sala responde solo `{"estado":"inactiva"}`.
  *Cubre:* RB-15, RB-21, RC. *Hecho cuando:* `restYStompEntreganLaMismaFoto` y `codigoSinSalaRespondeInactivaConHttp200` pasan.
- [x] **T-71** Responder 400 si el código no tiene 16 caracteres `0-9a-f` en minúscula.
  *Cubre:* RC. *Hecho cuando:* `codigoInvalidoDa400` pasa.
- [x] **T-72** `EmisorAcks`: enviar el ack por el socket del receptor, como máximo uno por segundo por (`sala`, `emisor`) con `LimitadorVentana`. Un error se cuenta como `errores_ack`.
  *Cubre:* RB-02, PU. *Hecho cuando:* `maximoUnAckPorSegundoPorSalaYEmisor`, `elAckSaleDelPuertoDelReceptor` y `unFalloAlEnviarElAckSeCuentaYNoCortaElHilo` pasan.
- [x] **T-73** Pedir el ack solo cuando el paquete fue aceptado.
  *Cubre:* RB-02. *Hecho cuando:* `respondeAckSoloAPaquetesAceptados`, `noRespondeAckSiRechazaPorLimite` y `noRespondeAckAlTipoNoSoportado` pasan.
- [x] **T-74** Prueba manual de punta a punta del backend.
  *Cubre:* RF-1, RF-3, RB-15. *Hecho cuando:* con `correr_app.py` en marcha, `curl http://localhost:8080/api/salas/<primeros 16 caracteres de la clave de config.ini>/estado` devuelve `estado` `activa` con 20 autos, y la ventana de la app dice Conectado.

# Tareas: Publicación por REST y STOMP, y acks

**Rama:** `feature/publicacion-rest-stomp`  
**Depende de:** [03](../03-salas-plantel/), [04](../04-clasificador/), [05](../05-vueltas/), [06](../06-gaps-carrera/)  
**Tareas:** T-62 a T-74  
**Cubre:** RF: RF-4, RF-5, RF-7, RF-8 · otros: RB-02, RB-15, RB-16, RB-17 (borrado), RB-21, RC, RNF-1, PU (ack)  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [ ] **T-62** Crear los `record` `EstadoSala` y `AutoEstado` con los campos de RC.
  *Cubre:* RC, C5, C8. *Hecho cuando:* `estadoSalaNoIncluyeClaveNiPinNiIp`, `laIpNoApareceEnLaFoto` y `contratoDeEstadoSalaCoincideConLaSpec` pasan.
- [ ] **T-63** Estado derivado de la sala (`activa`, `sin_datos`, `finalizada`) a partir del reloj.
  *Cubre:* RF-5, RB-16. *Hecho cuando:* `activaMenosDe3Segundos`, `sinDatosEntre3SegundosY2Minutos` y `finalizadaEntre2Y10Minutos` pasan.
- [ ] **T-64** Un paquete aceptado devuelve la sala a `activa` sin reiniciarla.
  *Cubre:* RB-16. *Hecho cuando:* `paqueteAceptadoVuelveAActivaSinReiniciar` y `salaFinalizadaConservaSuCodigo` pasan.
- [ ] **T-65** Armar la foto desde `Sala`: marcar `viejo` a los 1500 ms sin actualizar.
  *Cubre:* RF-5, RB-15. *Hecho cuando:* `marcaViejoElAutoSinActualizarHace1500ms` pasa.
- [ ] **T-65b** Llenar `gapLider`, `intervalo` y `vueltasDoblado` de la foto con `CalculadorGaps.calcular`, sobre las filas del clasificador y con el tipo confirmado.
  *Cubre:* RF-3, RB-14. *Hecho cuando:* `laFotoDeCarreraLlevaLosGaps` pasa.
- [ ] **T-66** Calcular `mejorGlobal` y `mejorPersonal` en la foto.
  *Cubre:* RF-7. *Hecho cuando:* `marcaMejorGlobalYPersonal` pasa.
- [ ] **T-67** `Tick`: borrar la sala a los 10 minutos y publicar `inactiva` una vez.
  *Cubre:* RB-17, RB-21. Incluye programar el `Tick` cada 250 ms. *Hecho cuando:* `borraLaSalaALos10Minutos` y `publicaInactivaAlBorrar` pasan.
- [ ] **T-68** `PublicadorEstado`: publicar solo si cambió la versión, y cada 1 s mientras está `sin_datos`.
  *Cubre:* RB-15, RNF-2. *Hecho cuando:* `publicaSoloSiCambioLaVersion` y `publicaEnElTickDe250ms` pasan.
- [ ] **T-69** Configurar STOMP con broker simple y publicar en `/topic/sala/{código}`.
  *Cubre:* RB-15, RNF-6. *Hecho cuando:* `publicaPorStompEnElTopicDeLaSala` pasa.
- [ ] **T-70** Mapa de fotos de solo lectura y `GET /api/salas/{código}/estado` con 200.
  *Cubre:* RB-15, RB-21, RC. *Hecho cuando:* `restYStompEntreganLaMismaFoto` y `codigoSinSalaRespondeInactivaConHttp200` pasan.
- [ ] **T-71** Responder 400 si el código no tiene 16 hexadecimales.
  *Cubre:* RC. *Hecho cuando:* `codigoInvalidoDa400` pasa.
- [ ] **T-72** `EmisorAcks`: enviar el ack por el mismo socket, como máximo uno por segundo por emisor.
  *Cubre:* RB-02, PU. *Hecho cuando:* `maximoUnAckPorSegundoPorEmisor` pasa.
- [ ] **T-73** Pedir el ack solo cuando el paquete fue aceptado.
  *Cubre:* RB-02. *Hecho cuando:* `respondeAckSoloAPaquetesAceptados`, `noRespondeAckSiRechazaPorLimite` y `noRespondeAckAlTipoNoSoportado` pasan.
- [ ] **T-74** Prueba manual de punta a punta del backend.
  *Cubre:* RF-1, RF-3, RB-15. *Hecho cuando:* con `correr_app.py` en marcha, `curl http://localhost:8080/api/salas/<código>/estado` devuelve `estado` `activa` con 20 autos, y la ventana de la app dice Conectado.

# Tareas: Historial de vueltas

**Rama:** `feature/vueltas`  
**Depende de:** [03](../03-salas-plantel/)  
**Tareas:** T-51 a T-55  
**Cubre:** RF: — · otros: RB-13, RNF-3  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [x] **T-51** `HistorialVueltas`, conectado al `timing` de cada auto: línea base sin registrar vuelta; `null` y `ultima` 0 no la cambian; un cambio de piloto la reinicia.
  *Cubre:* RB-13. *Hecho cuando:* `primerTimingEsLineaBase`, `datoNuloOCeroNoCambiaLaReferencia` y `cambioDePilotoReiniciaLaLineaBase` pasan.
- [x] **T-52** Registrar una vuelta cuando sube `vueltas` y cambia `ultima`, en cualquier orden; una `ultima` anterior vale solo 2 s.
  *Cubre:* RB-13. *Hecho cuando:* `registraVueltaCuandoSubeVueltasYCambiaUltima`, `aceptaElOrdenInversoDeLasDosSenales` y `descartaUltimaSinSubidaPasados2Segundos` pasan con `RelojFalso`.
- [x] **T-53** Registrar sin tiempo la vuelta cuya `ultima` no cambió en 2 s, o que sigue pendiente cuando `vueltas` vuelve a subir.
  *Cubre:* RB-13. *Hecho cuando:* `registraSinTiempoTrasDosSegundos` y `subidaConUnaPendienteLaCierraSinTiempo` pasan con `RelojFalso`.
- [x] **T-54** Saltos: registrar las intermedias sin tiempo, sin repetir números.
  *Cubre:* RB-13. *Hecho cuando:* `noDuplicaPorAutoYNumero` y `saltoDejaLasIntermediasSinTiempo` pasan.
- [x] **T-55** Baja de `vueltas` confirmada en dos `timing` de distinto `ts`: reiniciar historial y cruces; tope de 200 vueltas.
  *Cubre:* RB-13, RNF-3. *Hecho cuando:* `bajaAisladaSeIgnora`, `bajaRepetidaNoConfirma`, `bajaConfirmadaReiniciaHistorialYCruces` y `guardaComoMaximo200Vueltas` pasan.

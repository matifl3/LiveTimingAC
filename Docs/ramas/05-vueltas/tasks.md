# Tareas: Historial de vueltas

**Rama:** `feature/vueltas`  
**Depende de:** [03](../03-salas-plantel/)  
**Tareas:** T-51 a T-55  
**Cubre:** RF: — · otros: RB-13, RNF-3  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [ ] **T-51** `HistorialVueltas`: el primer `timing` de un auto fija la línea base sin registrar vuelta.
  *Cubre:* RB-13. *Hecho cuando:* `primerTimingEsLineaBase` pasa.
- [ ] **T-52** Registrar una vuelta cuando sube `vueltas` y cambia `ultima`, en cualquier orden.
  *Cubre:* RB-13. *Hecho cuando:* `registraVueltaCuandoSubeVueltasYCambiaUltima` y `aceptaElOrdenInversoDeLasDosSenales` pasan.
- [ ] **T-53** No duplicar por (auto, número) y dejar sin tiempo la vuelta intermedia de un salto.
  *Cubre:* RB-13. *Hecho cuando:* `noDuplicaPorAutoYNumero` y `saltoDeDosVueltasDejaLaIntermediaSinTiempo` pasan.
- [ ] **T-54** Registrar una vuelta con la misma `ultima` si pasaron 2 s.
  *Cubre:* RB-13. *Hecho cuando:* `registraMismaUltimaTrasDosSegundos` pasa con `RelojFalso`.
- [ ] **T-55** Si `vueltas` baja, reiniciar historial y cruces; tope de 200 vueltas.
  *Cubre:* RB-13, RNF-3. *Hecho cuando:* `vueltasQueBajaReiniciaHistorialYCruces` y `guardaComoMaximo200Vueltas` pasan.

# Tareas: Clasificador de posiciones

**Rama:** `feature/clasificador`  
**Depende de:** [03](../03-salas-plantel/)  
**Tareas:** T-47 a T-50  
**Cubre:** RF: RF-3, RF-6 · otros: RB-12  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [ ] **T-47** `Clasificador`: carrera por `posVivo`.
  *Cubre:* RF-3, RF-6, RB-12. *Hecho cuando:* `carreraOrdenaPorPosVivo` pasa.
- [ ] **T-48** Práctica y qualy por `mejor` mayor que 0, con los autos sin vuelta al final por `i`.
  *Cubre:* RF-6, RB-12. *Hecho cuando:* `practicaOrdenaPorMejorMayorACero` y `sinVueltaVaAlFinalPorIndice` pasan.
- [ ] **T-49** Desempate: gana quien marcó el tiempo primero.
  *Cubre:* RB-12. *Hecho cuando:* `empateLoGanaQuienMarcoPrimero` pasa.
- [ ] **T-50** Tipo -1, desconectados y slots sin piloto.
  *Cubre:* RF-3, RB-12. *Hecho cuando:* `tipoMenosUnoOrdenaPorPosVivoSinGaps`, `desconectadoVaAtenuadoAlFinal` y `ocultaSlotsSinPiloto` pasan.

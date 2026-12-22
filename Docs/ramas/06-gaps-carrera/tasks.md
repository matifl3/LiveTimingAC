# Tareas: Gaps e intervalos

**Rama:** `feature/gaps-carrera`  
**Depende de:** [03](../03-salas-plantel/), [05](../05-vueltas/)  
**Tareas:** T-56 a T-61  
**Cubre:** RF: RF-3 · otros: RB-14, RNF-3  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [ ] **T-56** `CalculadorGaps`: registrar el cruce de cada mini-sector (100 por pista), interpolado con el `ts` de la app.
  *Cubre:* RB-14. *Hecho cuando:* `interpolaConElTsDeLaApp` pasa.
- [ ] **T-57** Ignorar los retrocesos del `spline` al registrar cruces.
  *Cubre:* RB-14. *Hecho cuando:* `retrocesoDelSplineNoRegistraCruces` pasa.
- [ ] **T-58** Calcular el gap al líder y el intervalo en carrera.
  *Cubre:* RF-3, RB-14. *Hecho cuando:* `gapEnCarreraPorMiniSectores` pasa con dos autos a una diferencia conocida.
- [ ] **T-59** Doblados: `+N vueltas` según `vueltas + spline`.
  *Cubre:* RF-3, RB-14. *Hecho cuando:* `doblado` pasa para 1 y 2 vueltas.
- [ ] **T-60** Antes de la largada, los gaps son «sin dato».
  *Cubre:* RB-14. *Hecho cuando:* `antesDeLaLargadaGapsVacios` pasa.
- [ ] **T-61** Práctica y qualy: gap e intervalo como diferencia de `mejor`, y ningún gap sin tipo confirmado.
  *Cubre:* RF-3, RB-14. *Hecho cuando:* `practicaYQualyUsanDiferenciaDeMejor` pasa. También pasa `sinTipoConfirmadoNoHayGaps`.

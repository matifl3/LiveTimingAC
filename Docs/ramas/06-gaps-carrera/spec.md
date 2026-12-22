# Spec: Gaps e intervalos

**Rama:** `feature/gaps-carrera`  
**Depende de:** [03](../03-salas-plantel/), [05](../05-vueltas/)  
**Tareas:** T-56 a T-61  
**Cubre:** RF: RF-3 · otros: RB-14, RNF-3  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Calcular el gap al líder, el intervalo y los doblados en carrera, y la diferencia de `mejor` en práctica y qualy.

## Entra en esta rama

- Registro de cruces de 100 mini-sectores con interpolación por `ts`.
- Gap, intervalo y «+N vueltas».
- Gaps vacíos antes de la largada.
- Diferencia de `mejor` en práctica y qualy.

## No entra en esta rama

- Mostrar los gaps en la pantalla: rama 9.
- Sectores violeta y verde: V2.

## Funcionalidades del MVP que cubre

- **RF-3:** Tabla de posiciones: posición, piloto, auto, vueltas, última y mejor vuelta, gap al líder, intervalo y estado (en pista, en boxes, desconectado). Los desconectados se muestran atenuados al final de la tabla.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-14 | Gaps | La distancia de un auto es `vueltas + spline`. La pista se divide en 100 mini-sectores sobre `spline`; por cada auto se guarda el instante del último cruce de cada uno y el de la vuelta anterior, interpolado con el `ts` de la app. Solo cuenta el avance: un retroceso del `spline` (marcha atrás, trompo, vuelta a boxes) no registra cruces. En carrera, el gap es el tiempo en que el de atrás llega al punto donde pasó el de adelante. Los doblados (a 1 vuelta o más del líder, según la distancia) muestran “+N vueltas”. Antes de que el auto cruce por primera vez la línea de largada, los gaps son `—`. En práctica y qualy, gap e intervalo son la diferencia de `mejor` con el primero y con el anterior. Mientras no haya un tipo confirmado (-1), no hay gaps ni intervalos. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-56 a T-61).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

# Spec: Clasificador de posiciones

**Rama:** `feature/clasificador`  
**Depende de:** [03](../03-salas-plantel/)  
**Tareas:** T-47 a T-50  
**Cubre:** RF: RF-3, RF-6 · otros: RB-12  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Ordenar los autos de una sala según el tipo de sesión y decidir qué se oculta o se muestra atenuado.

## Entra en esta rama

- Orden por `posVivo` en carrera.
- Orden por `mejor` en práctica y qualy, con desempate.
- Reglas para `tipo` -1, desconectados y slots sin piloto.

## No entra en esta rama

- Gaps e intervalos: rama 6.
- Colores violeta y verde: rama 7 (cálculo) y rama 9 (pantalla).

## Funcionalidades del MVP que cubre

- **RF-3:** Tabla de posiciones: posición, piloto, auto, vueltas, última y mejor vuelta, gap al líder, intervalo y estado (en pista, en boxes, desconectado). Los desconectados se muestran atenuados al final de la tabla.
- **RF-6:** Orden por posición en vivo en carrera y por mejor vuelta en práctica y qualy.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-12 | Clasificador | Carrera por `posVivo`. Práctica y qualy por `mejor` mayor que 0, de menor a mayor; los autos sin vuelta van después, por `i`, y un empate lo gana quien marcó el tiempo primero. Con `tipo` -1 se ordena por `posVivo` y sin gaps, hasta que se confirme el tipo. Los slots sin piloto se ocultan; los de `conectado=false` van al final con estado desconectado. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-47 a T-50).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

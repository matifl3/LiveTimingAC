# Spec: Clasificador de posiciones

**Rama:** `feature/clasificador`  
**Depende de:** [03](../03-salas-plantel/)  
**Tareas:** T-47 a T-50  
**Cubre:** RF: RF-3 (orden, visibilidad y estado), RF-6 · otros: RB-12  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Ordenar los autos de una sala según el tipo de sesión y decidir qué se oculta y con qué número, nombre y estado se muestra cada uno.

## Entra en esta rama

- Orden por `posVivo` en carrera.
- Orden por `mejor` en práctica y qualy, con desempate, y la hora en que se marcó, guardada en cada auto.
- Reglas para `tipo` -1, desconectados y slots sin piloto.
- Número de posición, nombre a mostrar y estado (en pista, en boxes, desconectado).

## No entra en esta rama

- Gaps e intervalos, incluida la regla de no mostrarlos sin tipo confirmado: rama 6.
- Atenuar las filas de los desconectados: rama 9.
- Armar la foto y las demás columnas de RF-3: rama 7.
- Colores violeta y verde: rama 7 (cálculo) y rama 9 (pantalla).

## Funcionalidades del MVP que cubre

- **RF-3:** Tabla de posiciones: posición, piloto, auto, vueltas, última y mejor vuelta, gap al líder, intervalo y estado (en pista, en boxes, desconectado). Los desconectados se muestran atenuados al final de la tabla.
- **RF-6:** Orden por posición en vivo en carrera y por mejor vuelta en práctica y qualy.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-12 | Clasificador | Devuelve las filas visibles en orden, cada una con su posición (1 a n, sin huecos), el nombre a mostrar y el estado. **Visibilidad:** se oculta el auto sin piloto (`null` o vacío), salvo que esté desconectado y haya tenido nombre: se muestra con el último. **Tipo:** manda el último confirmado (0, 1 o 2), aunque el último recibido sea -1; -1 solo vale si nunca hubo uno. **Orden:** primero los conectados y al final los de `conectado=false`, cada grupo con el mismo criterio. En carrera y con -1, por `posVivo` mayor que 0, de menor a mayor. En práctica y qualy, por `mejor` mayor que 0, de menor a mayor. Los que no tienen el dato (`null`, 0 o ningún `timing`) van después, por `i`. **Empates:** en carrera y con -1, por `i`; en práctica y qualy gana quien marcó antes, según la hora del backend en que llegó ese `mejor`, y si coincide, por `i`. Esa hora se guarda cuando llega un `mejor` mayor que 0 distinto del último mayor que 0; un `null` o un 0 no la borran, un cambio de piloto sí. **Estado:** `desconectado` si `conectado=false` (`null` cuenta como conectado); si no, `boxes` si `boxes=true`; si no, `en_pista`. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-47 a T-50).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

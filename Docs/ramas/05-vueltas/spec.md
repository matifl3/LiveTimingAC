# Spec: Historial de vueltas

**Rama:** `feature/vueltas`  
**Depende de:** [03](../03-salas-plantel/)  
**Tareas:** T-51 a T-55  
**Cubre:** RF: — · otros: RB-13, RNF-3  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Registrar las vueltas de cada auto a partir de `vueltas` y `ultima`, sin duplicados y con tope de memoria.

## Entra en esta rama

- Línea base en el primer `timing` de cada auto.
- Detección de vuelta en cualquier orden de las dos señales.
- Duplicados, saltos, retroceso de `vueltas` y tope de 200.

## No entra en esta rama

- Las columnas Última y Mejor usan los valores del juego, no el historial.
- Gaps: rama 6.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-13 | Vueltas | Una vuelta se registra cuando `vueltas` sube y `ultima` pasa a un valor mayor que 0, en cualquier orden. Si tras 2 s `ultima` no cambió pero es mayor que 0, se registra igual (dos vueltas seguidas con el mismo tiempo exacto). El primer `timing` de un auto fija `vueltas` y `ultima` como línea base sin registrar vuelta. Se evita duplicar por (auto, número de vuelta). Un salto de más de una vuelta deja la intermedia sin tiempo. Si `vueltas` baja, se reinicia el historial de vueltas y los cruces de ese auto (por ejemplo, al reiniciar la carrera). Se guardan hasta 200 vueltas por auto. La columna Última y la Mejor usan los valores `ultima` y `mejor` del juego; el historial no los reemplaza. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-51 a T-55).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

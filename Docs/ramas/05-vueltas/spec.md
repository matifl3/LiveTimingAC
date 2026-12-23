# Spec: Historial de vueltas

**Rama:** `feature/vueltas`  
**Depende de:** [03](../03-salas-plantel/)  
**Tareas:** T-51 a T-55  
**Cubre:** RF: — · otros: RB-13, RNF-3  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Registrar las vueltas de cada auto a partir de `vueltas` y `ultima`, sin duplicados y con tope de memoria. En el MVP ningún componente consume el historial: se hace ahora para dejarlo listo para el detalle por piloto (V2) y se verifica con tests.

## Entra en esta rama

- Línea base de cada auto, también tras un cambio de piloto.
- Detección de vuelta en cualquier orden de las dos señales.
- Vueltas sin tiempo, saltos, baja confirmada de `vueltas` y tope de 200.
- Conectar el historial a la aplicación de cada `timing` y `sesion`.

## No entra en esta rama

- Publicar el historial. Las columnas Última y Mejor salen de los valores del juego y se prueban en la rama 7, no acá.
- Gaps: rama 6.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-13 | Vueltas | Se evalúa con cada `timing` aplicado al auto y con el reloj del backend. **Referencias:** cada auto recuerda el último `vueltas` contado y la última `ultima` mayor que 0; `null` es sin dato y no cambia ninguna, y un `ultima` 0 tampoco. **Línea base:** la fija el primer `timing` del auto con `vueltas` con dato, sin registrar vuelta; desde ahí, cualquier `ultima` mayor que 0 distinta de la referencia es un cambio, aunque sea la primera. Un auto nuevo en el plantel o un cambio de piloto (RB-09) empiezan de cero: sin historial, referencias ni nada pendiente. **Vuelta:** cuando `vueltas` supera la referencia se abre la vuelta con ese número, y su `ts` es el de ese `timing`. `ultima` cambió si llega un valor mayor que 0 distinto de su referencia. Si el cambio llega en el mismo `timing` o después, la vuelta se registra con ese tiempo, aunque hayan pasado más de 2 s. Si llegó antes, sirve solo si la subida llega 2 s después como máximo; si no, se descarta. Si cambia varias veces, vale la última. Cada cambio se usa para una sola vuelta. **Sin tiempo:** si un `timing` llega 2 s o más después de la subida y `ultima` sigue sin cambiar (incluso si es 0 o `null`), la vuelta se registra con tiempo `null`; nunca se repite el anterior. También queda sin tiempo una vuelta pendiente cuando `vueltas` vuelve a subir. Si el auto no manda más `timing`, la pendiente no se registra. **Saltos:** si `vueltas` sube más de 1, todas las intermedias se registran sin tiempo, y la última sigue la regla normal. Vale también para las vueltas perdidas en un silencio o un reemplazo de emisor. **Bajas:** un `vueltas` menor que la referencia no registra nada ni cambia las referencias. Si el siguiente `vueltas` con dato de ese auto también es menor (aunque no sea igual) y llega con otro `ts`, se borran el historial, los cruces y lo pendiente, y ese `timing` pasa a ser la línea base; si no, la baja se ignora. Un `vueltas` menor con el mismo `ts` que el de la baja es un datagrama repetido: no confirma ni descarta. Rige igual después de reemplazar al emisor. Por eso un número de vuelta nunca se registra dos veces. Se guardan hasta 200 vueltas por auto, contando las que no tienen tiempo; al pasarse se borra la más vieja. El `ts` solo es comparable entre vueltas del mismo emisor; el orden lo da el número. La columna Última y la Mejor usan los valores `ultima` y `mejor` del juego; el historial no los reemplaza. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-51 a T-55).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

# Spec: Gaps e intervalos

**Rama:** `feature/gaps-carrera`  
**Depende de:** [03](../03-salas-plantel/), [05](../05-vueltas/)  
**Tareas:** T-56 a T-61  
**Cubre:** RF: RF-3 · otros: RB-14, RNF-3  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Calcular el gap al líder, el intervalo y los doblados en carrera, y la diferencia de `mejor` en práctica y qualy.

## Entra en esta rama

- Registro de cruces de 100 mini-sectores con interpolación por `ts`, con cada `timing` aplicado.
- Gap, intervalo y «+N vueltas».
- Gaps vacíos antes de la largada.
- Diferencia de `mejor` en práctica y qualy.

## No entra en esta rama

- Mostrar los gaps en la pantalla: rama 9.
- Llamar al cálculo para armar la foto: rama 7.
- Sectores violeta y verde: V2.

## Funcionalidades del MVP que cubre

- **RF-3 (parcial: gap, intervalo y doblados):** Tabla de posiciones: posición, piloto, auto, vueltas, última y mejor vuelta, gap al líder, intervalo y estado (en pista, en boxes, desconectado). Los desconectados se muestran atenuados al final de la tabla.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-14 | Gaps | **Distancia:** `vueltas + spline`. **Cruces:** la pista se divide en 100 mini-sectores con bordes en `k/100` de `spline`. Con cada `timing` aplicado al auto, cada borde avanzado entre la muestra anterior y la actual es un cruce: su instante se interpola linealmente con el `ts` de la app y se guarda con su número de vuelta. Por borde se guardan el último cruce y el de la vuelta anterior. Solo se registra un borde posterior, por vuelta y borde, al último registrado, así que un retroceso (marcha atrás, trompo) y repasar después lo recorrido no registran nada. Tampoco registra un avance de más de 0,1 de vuelta entre dos muestras (teletransporte a boxes o hueco largo); se sigue desde la muestra nueva. La excepción es un salto de entre 0,9 y 1,1 vueltas, en cualquier sentido, que no es real (retroceso sobre la línea, o `vueltas` y `spline` que no cambiaron juntos): esa muestra se ignora y se sigue desde la anterior. Un `spline` 1.0 todavía no cruzó la línea y cuenta como 0,9999. Una muestra con `spline` o `vueltas` en `null` y una baja aislada de `vueltas` (RB-13) se ignoran. La muestra anterior y el último registrado se borran junto con los cruces (RB-06, RB-09, RB-10 y RB-13). **Carrera:** el líder es la primera fila del clasificador (RB-12) y «el de adelante», la fila anterior. El gap al líder es el tiempo entre que el líder y el auto cruzaron, en la misma vuelta, el último borde que cruzó el auto; el intervalo es lo mismo contra la fila anterior. Van en ms y solo cambian al cruzar un borde o al cambiar el orden, así que un auto detenido conserva el último. No hay gap, intervalo ni doblado hasta que el auto y su referencia tengan `vueltas` de 1 o más. **Doblados:** si la distancia del líder menos la del auto es 1 o más, `vueltasDoblado` es la parte entera (“+N vueltas”) y `gapLider` es `null`. El intervalo de un auto a 1 vuelta o más de la fila anterior es `null`. Sin doblado, `vueltasDoblado` es `null`. **Sin dato (`null`):** el gap y el intervalo del líder, los de un desconectado, un resultado negativo y cuando falta el cruce de alguno de los dos en ese borde y vuelta. **Práctica y qualy:** gap e intervalo son la diferencia de `mejor` con la primera fila y con la anterior; son `null` para la primera fila, para un desconectado, si falta alguno de los dos `mejor` o si el resultado es negativo, y `vueltasDoblado` es siempre `null`. Mientras no haya un tipo confirmado (-1), no hay gaps, intervalos ni doblados. |

## Límites aceptados

- Quien entra con la carrera empezada figura doblado por las vueltas que no corrió.
- El protocolo no informa la bandera: los gaps siguen cambiando en la vuelta de enfriamiento.
- Falta probar dentro de AC si `vueltas` y `spline` cambian juntos en la línea y si el `ts` avanza con el juego en pausa.
- En una carrera offline, el `ts` sigue corriendo en pausa: tras reanudar, los gaps quedan inflados por lo que duró hasta llegar a bordes que la referencia cruzó después.

## Criterios de aceptación

- [x] Todas las tareas de `tasks.md` están tildadas (T-56 a T-61).
- [x] Pasa `cd backend && ./mvnw test`.
- [x] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [x] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [x] La rama entra a `developer` por pull request (C15).

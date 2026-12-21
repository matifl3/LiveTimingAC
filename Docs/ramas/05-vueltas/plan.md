# Plan: Historial de vueltas

**Rama:** `feature/vueltas`  
**Depende de:** [03](../03-salas-plantel/)  
**Tareas:** T-51 a T-55  
**Cubre:** RF: — · otros: RB-13, RNF-3  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `salas` | `HistorialVueltas` | Detección de vueltas, línea base, duplicados y tope de 200 vueltas. | RB-13 |

## Modelo de datos

Cada `Auto` guarda hasta 200 `Vuelta` (`numero`, `tiempo`, `ts`) y su `lineaBase` (`vueltas` y `ultima` del primer `timing`). Cuando `vueltas` baja, se vacían las vueltas y los cruces de ese auto.

## Decisiones justificadas

_Esta rama no toma decisiones propias: aplica los principios de la constitución y las decisiones del plan maestro._

## Estrategia de tests

- Clase común, sin Spring, con `RelojFalso` para la regla de los 2 segundos.

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-13 | `registraVueltaCuandoSubeVueltasYCambiaUltima`, `aceptaElOrdenInversoDeLasDosSenales`, `registraMismaUltimaTrasDosSegundos`, `primerTimingEsLineaBase`, `noDuplicaPorAutoYNumero`, `saltoDeDosVueltasDejaLaIntermediaSinTiempo`, `vueltasQueBajaReiniciaHistorialYCruces`, `guardaComoMaximo200Vueltas` |

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

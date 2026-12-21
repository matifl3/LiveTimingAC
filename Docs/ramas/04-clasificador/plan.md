# Plan: Clasificador de posiciones

**Rama:** `feature/clasificador`  
**Depende de:** [03](../03-salas-plantel/)  
**Tareas:** T-47 a T-50  
**Cubre:** RF: RF-3, RF-6 · otros: RB-12  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `salas` | `Clasificador` | Orden y visibilidad según el tipo de sesión. | RB-12, RF-3, RF-6 |

## Modelo de datos

El clasificador solo lee de cada `Auto`: `posVivo`, `mejor`, `conectado`, `piloto` e `i`. Para el desempate necesita el `ts` en que se marcó la mejor vuelta, que se guarda en el `Auto` cuando `mejor` cambia.

## Decisiones justificadas

_Esta rama no toma decisiones propias: aplica los principios de la constitución y las decisiones del plan maestro._

## Estrategia de tests

- Clase común, sin Spring.

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-12 | `carreraOrdenaPorPosVivo`, `practicaOrdenaPorMejorMayorACero`, `sinVueltaVaAlFinalPorIndice`, `empateLoGanaQuienMarcoPrimero`, `tipoMenosUnoOrdenaPorPosVivoSinGaps`, `desconectadoVaAtenuadoAlFinal`, `ocultaSlotsSinPiloto` |

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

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

Cada `Auto` guarda hasta 200 `Vuelta` (`numero`, `tiempo`, que puede ser `null`, y `ts`), sus referencias (`vueltas` contadas y última `ultima` mayor que 0), la vuelta pendiente, la `ultima` cambiada que espera su subida (con la hora del `Clock`) y el `ts` de la baja sin confirmar. Una baja confirmada o un cambio de piloto vacían todo eso; la baja confirmada además borra los cruces.

## Decisiones justificadas

_Esta rama no toma decisiones propias: aplica los principios de la constitución y las decisiones del plan maestro._

## Estrategia de tests

- Clase común, sin Spring, con `RelojFalso` para la regla de los 2 segundos.

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-13 | `registraVueltaCuandoSubeVueltasYCambiaUltima`, `aceptaElOrdenInversoDeLasDosSenales`, `descartaUltimaSinSubidaPasados2Segundos`, `primerTimingEsLineaBase`, `datoNuloOCeroNoCambiaLaReferencia`, `registraSinTiempoTrasDosSegundos`, `subidaConUnaPendienteLaCierraSinTiempo`, `noDuplicaPorAutoYNumero`, `saltoDejaLasIntermediasSinTiempo`, `bajaAisladaSeIgnora`, `bajaRepetidaNoConfirma`, `bajaConfirmadaReiniciaHistorialYCruces`, `cambioDePilotoReiniciaLaLineaBase`, `guardaComoMaximo200Vueltas` |

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

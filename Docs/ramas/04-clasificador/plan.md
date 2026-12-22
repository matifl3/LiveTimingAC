# Plan: Clasificador de posiciones

**Rama:** `feature/clasificador`  
**Depende de:** [03](../03-salas-plantel/)  
**Tareas:** T-47 a T-50  
**Cubre:** RF: RF-3, RF-6 · otros: RB-12  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `salas` | `Clasificador` | A partir de una `Sala` devuelve la lista ordenada de filas (auto, posición, nombre y estado). Lo llama solo el hilo escritor, porque lee estado mutable (C5). | RB-12, RF-3, RF-6 |

## Modelo de datos

El clasificador lee de la `Sala` el último tipo confirmado y el plantel, y de cada `Auto`: `i`, `piloto`, el último nombre, `posVivo`, `mejor`, `boxes`, `conectado` y la hora de la mejor vuelta. No cambia nada. La hora (`Instant` del `Clock`) se guarda en el `Auto` al aplicar un `timing`; no usa el `ts` de la app, que vuelve a cero cuando cambia el emisor.

## Decisiones justificadas

_Esta rama no toma decisiones propias: aplica los principios de la constitución y las decisiones del plan maestro._

## Estrategia de tests

- Clase común, sin Spring.

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-12 | `carreraOrdenaPorPosVivo`, `sinPosVivoVaAlFinalPorIndice`, `numeraSinHuecos`, `practicaOrdenaPorMejorMayorACero`, `sinVueltaVaAlFinalPorIndice`, `empateLoGanaQuienMarcoPrimero`, `laHoraDelMejorSobreviveAlReemplazoDelEmisor`, `cambioDePilotoBorraLaHoraDelMejor`, `sinTipoConfirmadoOrdenaPorPosVivo`, `tipoMenosUnoMantieneElUltimoTipoConfirmado`, `desconectadoVaAlFinalConEstado`, `desconectadoSinNombreSeMuestraConElUltimo`, `ocultaSlotsSinPiloto`, `estadoBoxesOEnPista` |

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

# Plan: Esqueleto del backend y tests de constitución

**Rama:** `feature/esqueleto-backend`  
**Depende de:** ninguna  
**Tareas:** T-01 a T-08  
**Cubre:** RF: — · otros: C1, C2, C4, C5, C11, RNF-7  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `soporte` | `ConfiguracionReloj` | Expone el `Clock` como único origen del tiempo. | C11 |

## Modelo de datos

Sin modelo de datos: solo el `Clock`.

## Decisiones justificadas

_Esta rama no toma decisiones propias: aplica los principios de la constitución y las decisiones del plan maestro._

## Estrategia de tests

- Cuatro tests de constitución en `src/test`: persistencia (C4), sin `synchronized` ni `Lock` en `salas` (C5), sin `Thread.sleep` ni `Instant.now()` (C11) y dependencias permitidas (C1).
- Test de contexto de Spring.

### Reglas y sus tests (C9)

_No hay filas de la matriz para esta rama; los tests están en la lista de tareas._

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

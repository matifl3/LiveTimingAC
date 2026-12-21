# Plan: Mejoras de la app de Python

**Rama:** `feature/app-python-mejoras`  
**Depende de:** [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-99 a T-104  
**Cubre:** RF: RF-2 · otros: AP-1, AP-2, AP-3, AP-5, C6, C14  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Cambio | Módulo | Cubre |
| --- | --- | --- |
| Reintentar abrir el socket si falla el DNS o la red | `lt/emisor.py`, `LiveTiming.py` | AP-1 |
| Clave en un archivo aparte de `config.ini` | `lt/config.py` | AP-2, RF-2 |
| Validar el origen y el formato de los acks | `lt/emisor.py` | AP-3 |
| Entregar con `diagnostico=0` y el host real | `config.ini` | AP-4 |
| Código del link de 16 caracteres | `lt/config.py`, `lt/ventana.py` | AP-5, RF-2 |

## Modelo de datos

Sin modelo de datos nuevo. La clave pasa de `config.ini` a un archivo aparte que `git` ignora.

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D17 | **La app de Python hace el reintento del socket dentro del tick,** con un intervalo, y no con un hilo nuevo. | No agrega concurrencia dentro del juego y mantiene C14. | Un hilo de reconexión. Más riesgo de tirar el juego. | AP-1, C14 |

## Estrategia de tests

- `python tests/check_py33.py` debe salir con 0 después de cada cambio.
- La app real contra el listener con el `ac` falso.

### Reglas y sus tests (C9)

_No hay filas de la matriz para esta rama; los tests están en la lista de tareas._

### Verificación manual

- T-104: prueba dentro de AC.

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

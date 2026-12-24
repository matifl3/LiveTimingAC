# Plan: Despliegue en el VPS

**Rama:** `feature/despliegue`  
**Depende de:** [08](../08-limites-y-diagnostico/), [09](../09-frontend-sala/), [10](../10-app-python-mejoras/) y las ramas de V2 (se hace al final; ver [Índice](../../task.md))  
**Tareas:** T-105 a T-112  
**Cubre:** RF: — · otros: RNF-1 a RNF-7, AP-4, C1 a C15  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

_No hay módulos nuevos de código de aplicación en esta rama._

## Modelo de datos

Sin modelo de datos: es configuración e infraestructura.

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D16 | **Caddy sirve el frontend compilado y reenvía `/api` y `/ws`** al backend. | Es lo que fija la spec; sin CORS y con `wss`. | Que Spring sirva los estáticos: un solo artefacto, pero ata el despliegue del frontend al del backend. | RNF-6 |

## Estrategia de tests

- Los tests de constitución y los de cada rama deben pasar sobre `developer` antes de abrir el PR a `main`.

### Reglas y sus tests (C9)

_No hay filas de la matriz para esta rama; los tests están en la lista de tareas._

### Verificación manual

- T-107: `wss` y `/api` por Caddy.
- T-108: UDP 9600 abierto; `correr_app.py --host <vps>` muestra Conectado.
- T-110: 100 salas durante 5 minutos.
- T-111: 10 mediciones de latencia.

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

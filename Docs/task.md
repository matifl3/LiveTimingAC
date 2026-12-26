# Índice de tareas: Live timing AC

El trabajo está dividido en 11 ramas. Cada una tiene su carpeta en `docs/ramas/` con tres documentos:

- **`spec.md`:** qué entra y qué no, el texto de la spec general que implementa y sus criterios de aceptación.
- **`plan.md`:** módulos, modelo de datos, decisiones con su alternativa descartada y estrategia de tests.
- **`tasks.md`:** las tareas, de menos de 30 minutos, con casilla y «Hecho cuando».

Las tareas se tildan solo en el `tasks.md` de cada rama. Este índice no repite las casillas.

La arquitectura general, el modelo de datos completo y las decisiones compartidas están en el [plan maestro](plan.md). Los principios están en la [constitución](constitucion.md). Cada rama sale de `developer` y vuelve a `developer` por pull request (C15).

## Ramas, en orden de dependencia

| # | Rama | Nombre git | Tareas | RF | Depende de | Documentos |
| --- | --- | --- | --- | --- | --- | --- |
| 01 | [Esqueleto del backend y tests de constitución](ramas/01-esqueleto-backend/) | `feature/esqueleto-backend` | T-01 a T-08 | — | — | [spec](ramas/01-esqueleto-backend/spec.md) · [plan](ramas/01-esqueleto-backend/plan.md) · [tareas](ramas/01-esqueleto-backend/tasks.md) |
| 02 | [Parser de paquetes y receptor UDP](ramas/02-parser-paquetes/) | `feature/parser-paquetes` | T-09 a T-21 | — | 01 | [spec](ramas/02-parser-paquetes/spec.md) · [plan](ramas/02-parser-paquetes/plan.md) · [tareas](ramas/02-parser-paquetes/tasks.md) |
| 03 | [Salas, plantel y reglas de consistencia](ramas/03-salas-plantel/) | `feature/salas-plantel` | T-22 a T-46 | RF-1 | 02 | [spec](ramas/03-salas-plantel/spec.md) · [plan](ramas/03-salas-plantel/plan.md) · [tareas](ramas/03-salas-plantel/tasks.md) |
| 04 | [Clasificador de posiciones](ramas/04-clasificador/) | `feature/clasificador` | T-47 a T-50 | RF-3, RF-6 | 03 | [spec](ramas/04-clasificador/spec.md) · [plan](ramas/04-clasificador/plan.md) · [tareas](ramas/04-clasificador/tasks.md) |
| 05 | [Historial de vueltas](ramas/05-vueltas/) | `feature/vueltas` | T-51 a T-55 | — | 03 | [spec](ramas/05-vueltas/spec.md) · [plan](ramas/05-vueltas/plan.md) · [tareas](ramas/05-vueltas/tasks.md) |
| 06 | [Gaps e intervalos](ramas/06-gaps-carrera/) | `feature/gaps-carrera` | T-56 a T-61 | RF-3 | 03, 05 | [spec](ramas/06-gaps-carrera/spec.md) · [plan](ramas/06-gaps-carrera/plan.md) · [tareas](ramas/06-gaps-carrera/tasks.md) |
| 07 | [Publicación por REST y STOMP, y acks](ramas/07-publicacion-rest-stomp/) | `feature/publicacion-rest-stomp` | T-62 a T-74 | RF-4, RF-5, RF-7, RF-8 | 03, 04, 05, 06 | [spec](ramas/07-publicacion-rest-stomp/spec.md) · [plan](ramas/07-publicacion-rest-stomp/plan.md) · [tareas](ramas/07-publicacion-rest-stomp/tasks.md) |
| 08 | [Límites, espectadores y diagnóstico](ramas/08-limites-y-diagnostico/) | `feature/limites-y-diagnostico` | T-75 a T-80 | — | 02, 07 | [spec](ramas/08-limites-y-diagnostico/spec.md) · [plan](ramas/08-limites-y-diagnostico/plan.md) · [tareas](ramas/08-limites-y-diagnostico/tasks.md) |
| 09 | [Frontend Angular de la sala](ramas/09-frontend-sala/) | `feature/frontend-sala` | T-81 a T-98, T-83b, T-89b, T-89c, T-98b | RF-3, RF-4, RF-5, RF-6, RF-7, RF-8, RF-9 | 07, 08 | [spec](ramas/09-frontend-sala/spec.md) · [plan](ramas/09-frontend-sala/plan.md) · [tareas](ramas/09-frontend-sala/tasks.md) |
| 10 | [Mejoras de la app de Python](ramas/10-app-python-mejoras/) | `feature/app-python-mejoras` | T-99 a T-104, T-99b, T-103b | RF-2 | 07 | [spec](ramas/10-app-python-mejoras/spec.md) · [plan](ramas/10-app-python-mejoras/plan.md) · [tareas](ramas/10-app-python-mejoras/tasks.md) |
| 11 | [Despliegue en el VPS](ramas/11-despliegue/) | `feature/despliegue` | T-105 a T-112 | — | 08, 09, 10 y V2 | [spec](ramas/11-despliegue/spec.md) · [plan](ramas/11-despliegue/plan.md) · [tareas](ramas/11-despliegue/tasks.md) |

La rama 11 se hace última, después de las ramas de V2, aunque conserva su número. Cada rama de V2 recibe su spec, plan y tareas cuando le toca.

## Ramas de V2, en orden

| # | Rama | Nombre git | Qué entra | Toca |
| --- | --- | --- | --- | --- |
| 12 | [Vueltas y ritmo](ramas/12-vueltas-y-ritmo/) | `feature/vueltas-y-ritmo` | Detalle por piloto, gráfico de ritmo, columna de ritmo y exportar CSV/JSON | backend, frontend |
| 13 | [Seguir a un piloto](ramas/13-seguir-piloto/) | `feature/seguir-piloto` | `?piloto=7`, tendencia y feed de eventos | frontend |
| 14 | [Datos de carrera](ramas/14-datos-carrera/) | `feature/datos-carrera` | Posiciones ganadas y perdidas, paradas, velocidad máxima, posible incidente y barra de posición en pista | backend, frontend |
| 15 | [Fin de sesión](ramas/15-fin-de-sesion/) | `feature/fin-de-sesion` | Tiempo restante, vueltas totales, bandera a cuadros, resultado final y sesión anterior | app, protocolo, backend, frontend |
| 16 | [Entrada sin link](ramas/16-entrada-sin-link/) | `feature/entrada-sin-link` | PIN, sala recordada, coincidencia por IP y pantalla de inicio | app, backend, frontend |
| 17 | Mapa | `feature/mapa` | Autos sobre la pista con movimiento interpolado | a definir |
| 18 | Sectores | `feature/sectores` | Sectores violeta y verde | a definir |
| 19 | Presentación | `feature/presentacion` | Tema oscuro, modo compacto y pantalla completa, QR y ES/EN | frontend |

Quedan fuera de estas ramas el emisor de respaldo y el filtro por clase. La rama 15 empieza con una prueba dentro de AC (T-152 a T-154): de ella depende cómo se detecta la llegada de cada auto. En la 17 falta resolver de dónde sale el trazado, y en la 18, los tiempos de sector de todos los autos.

## Cómo revisar una rama

1. Leer `spec.md`: ¿el alcance y los criterios de aceptación son los correctos?
2. Leer `plan.md`: ¿las decisiones y los tests alcanzan?
3. Leer `tasks.md`: ¿cada «Hecho cuando» se puede comprobar?
4. Aprobar o pedir cambios antes de empezar esa rama.

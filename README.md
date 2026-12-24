# LiveTiming AC

Live timing para Assetto Corsa: una página web que muestra en tiempo real las posiciones, los gaps y los tiempos por vuelta de todos los pilotos de una sesión (práctica, qualy o carrera).

Está pensado para que un piloto corra y su ingeniero lo siga desde otro lugar, con solo abrir un link, sin instalar nada.

## Estado

El sistema funciona en una sola PC (juego, backend y navegador en la misma máquina). **Falta el despliegue en un servidor**, que es lo que permite seguir la sesión desde otra red.

## Cómo funciona

```
App de Python en AC  ──UDP──►  Backend (Spring Boot)  ──STOMP / REST──►  Navegador (Angular)
```

Los datos van en un solo sentido. El backend guarda las salas en memoria: no hay base de datos, usuarios ni login.

| Carpeta | Contenido | Tecnología |
| --- | --- | --- |
| `AppPython/` | App que corre dentro del juego, con sus tests | Python 3.3 (el que trae AC), solo librería estándar |
| `backend/` | Recibe los paquetes, mantiene las salas y las publica | Java 21, Spring Boot 4 |
| `frontend/` | Tabla en vivo de la sala | Angular 21 |
| `Docs/` | Constitución, plan y documentos de cada rama | |

## Probarlo en tu PC

Hace falta Assetto Corsa (Windows), Java 21 y Node.js con npm.

1. **App del juego.** Copiar `AppPython/apps/python/LiveTiming` a `<Steam>\steamapps\common\assettocorsa\apps\python\` y activarla. La configuración de fábrica ya apunta a `127.0.0.1`.
2. **Backend**, en una terminal:

   ```
   cd backend
   ./mvnw spring-boot:run
   ```

3. **Frontend**, en otra:

   ```
   cd frontend
   npm ci
   npm start
   ```

4. Entrar a una sesión en AC y abrir el link que muestra la ventana de LiveTiming.

El link identifica tu sala. Cualquiera que lo tenga puede ver la sesión.

## Tests

```
cd backend && ./mvnw -B clean test
cd frontend && npm test -- --watch=false
cd AppPython && python -m unittest discover -s tests && python tests/check_py33.py
```

## Documentación

- [Spec general](Spec%20Live%20timing%20para%20Assetto%20Corsa.md): qué hace el sistema, protocolo y reglas.
- [App del juego](AppPython/apps/python/LiveTiming/README.md): instalación, configuración, paquetes y simulador para probar sin el juego.
- [Plan](Docs/plan.md) e [índice de ramas](Docs/task.md).

## Cómo se trabaja

Cada rama sale de `developer` y vuelve a `developer` por pull request. `main` solo recibe cambios desde `developer`.

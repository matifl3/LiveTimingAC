# CLAUDE.md

Guía para Claude Code (claude.ai/code) al trabajar en este repositorio.

## Proyecto

Live timing para Assetto Corsa (AC): una página web que muestra en tiempo real posiciones, gaps y tiempos por vuelta de todos los pilotos de una sesión (práctica, qualy o carrera). El caso principal es un piloto que corre y un ingeniero que lo sigue desde otro PC y otra red, con solo abrir un link, sin instalar nada.

La spec completa está en `Spec Live timing para Assetto Corsa.md`: leerla antes de diseñar cualquier cosa más allá de la app de Python. Los datos fluyen en un solo sentido: **app de Python en AC → UDP → backend (Spring Boot, salas en memoria) → navegador (Angular, STOMP/REST)**. Las tres partes funcionan y se amplían por ramas; el estado de cada una está en `MEMORY.md` y la lista de ramas en `Docs/task.md`. Falta el despliegue (rama 11), que se hace al final de la V2.

### Tecnología

- **App de AC:** Python 3.3.5 x64 embebido en el juego, solo librería estándar.
- **Backend:** Java 21, Spring Boot 4, Jackson 3, JUnit y AssertJ. Todo en memoria, sin base de datos ni login. Publica por REST (`/api`) y por WebSocket con STOMP (`/ws`).
- **Frontend:** Angular 21 con TypeScript, RxJS y `@stomp/stompjs`; tests con Vitest. Solo lectura.
- **Despliegue previsto:** un VPS con proxy (Caddy o nginx) y `wss`.

### Estructura

- `AppPython/apps/python/LiveTiming/`: la app de Python (ya probada dentro de AC).
- `AppPython/tests/`: scripts de prueba que usan un módulo `ac` falso en `tests/fake_ac/`.
- `backend/`: el backend, con los paquetes `recepcion` (UDP y parser), `salas` (estado y reglas), `publicacion` (REST, STOMP y la foto `EstadoSala`) y `soporte`.
- `Docs/`: constitución (`constitucion.md`), plan maestro (`plan.md`), índice (`task.md`) y una carpeta por rama (`ramas/NN-nombre/` con `spec.md`, `plan.md` y `tasks.md`). La spec general de la raíz prevalece sobre las de rama.
- `frontend/`: la página de la sala (`/s/{código}`). Todo está en `src/app/`: servicios (`servicio-*.ts`), componentes, funciones puras y los textos de la interfaz, solo en `textos.ts`. `proxy.conf.json` manda `/api` y `/ws` al backend en el 8080.
- `.github/workflows/ci.yml`: corre los tests del backend, del frontend y de la app (`unittest` y `check_py33.py`) en cada pull request.

## Comandos

Los de la app se ejecutan desde `AppPython/` con un Python moderno. Las pruebas están fuera de la carpeta de la app de AC y usan un módulo `ac` falso. Los tests usan `unittest`, de la librería estándar; no hay linter ni paso de build.

### Ejecutar

```
python tests/listener.py                   # terminal 1: backend UDP falso en :9600, responde con acks
python tests/correr_app.py                 # terminal 2: corre el LiveTiming.py real con ac falso (20 autos, 30 s)
python tests/correr_app.py --autos 20 --segundos 0 --velocidad 4 --silencioso   # simulador continuo
python tests/correr_app.py --cambio 6      # simula un cambio de sesión a los 6 s
python tests/correr_app.py --largada 10    # simula grilla y largada a los 10 s, una parada y un auto detenido
python tests/correr_app.py --tipo 0        # 0 práctica, 1 qualy, 2 carrera (memoria compartida simulada, solo Windows)
python tests/listener.py --sin-ack         # prueba el estado "Sin conexion"
python tests/listener.py --completo        # imprime el JSON completo
```

Backend, desde `backend/`: `./mvnw spring-boot:run` (escucha UDP en el 9600, propiedad `livetiming.udp.puerto`). Para usarlo con el frontend local hay que agregar `-Dspring-boot.run.arguments=--livetiming.origen-publico=http://localhost:4200`.

Frontend, desde `frontend/`: `npm ci` la primera vez y después `npx ng serve`. La sala se abre en `http://localhost:4200/s/` más los primeros 16 caracteres de la clave.

### Test

```
python -m unittest discover -s tests       # tests automáticos (los métodos llevan el prefijo test_)
python tests/check_py33.py                 # chequeo estático de sintaxis que Python 3.3 no puede ejecutar: correrlo después de cada cambio en la app
```

Backend, desde `backend/`: `./mvnw -B clean test`. El `clean` evita errores de «Unresolved compilation problem» cuando el IDE compila en `target/`.

Frontend, desde `frontend/`: `npx ng test --watch=false`.

Los logs dentro del juego van a `Documentos\Assetto Corsa\logs\py_log.txt` (líneas con el prefijo `[LiveTiming]`). Con `diagnostico=1` en `config.ini` se vuelcan ahí los detalles de la API y de los autos.

## Estilos

### Versión del lenguaje

- App de Python: Python 3.3 (ver restricciones más abajo).
- Backend: Java 21 (records, `switch` con pattern matching, `sealed`).
- Frontend: TypeScript 5.9, el que trae Angular 21.

### Convenciones de nombres

- Python: `snake_case` para funciones y variables, siguiendo lo que ya hay en `lt/`.
- Java: clases en `PascalCase`, métodos y variables en `camelCase`, constantes en `MAYUSCULAS_CON_GUION_BAJO`, paquetes en minúsculas.
- Los nombres de clases del backend están en español y cada una responde a una pieza de la tabla «Reglas del backend» de la spec: `ReceptorUdp`, `ParserPaquetes`, `ProcesadorPaquetes`, `RegistroSalas`, `Sala`, `EstadoSala`, etc.
- Los campos del protocolo UDP se escriben tal cual están en la spec (`t`, `sala`, `emisor`, `seq`, `ts`, `spline`, `posVivo`, `ultima`, `mejor`) y no se renombran.
- Angular: archivos con guiones, como pide la guía de estilo de Angular.

### Idioma

- Código, comentarios, identificadores, logs y documentación: español.
- Términos técnicos del framework (`controller`, `service`, `stomp`, `ack`): se dejan en inglés.
- Respuestas al usuario: español rioplatense, directo y breve.

## App de Python (`AppPython/apps/python/LiveTiming/`)

Corre dentro del **Python 3.3.5 x64** que trae AC. Restricciones duras:

- Sin f-strings, type hints, operador walrus, desempaquetado de PEP 448, `_` en literales numéricos ni APIs de la librería estándar posteriores a 3.3. Usar `'{0}'.format(...)`.
- Solo librería estándar. AC no trae `_socket.pyd`: la app antepone `stdlib64/` a `sys.path` solo cuando corre en 3.3 (con un Python moderno, las pruebas usan el socket nativo).
- Nada puede tirar el juego: el trabajo de cada tick va dentro de `try/except` y se registra con `_log_excepcion` (la primera vez y luego cada 500).

Estructura y responsabilidades:

- `LiveTiming.py`: puntos de entrada de AC (`acMain`, `acUpdate`, `acShutdown`). `acUpdate` solo acumula `deltaT`; el trabajo real corre cada `send_interval` (0,5 s): envía `timing`, envía `sesion` cuando cambia la «firma» de la sesión (pista, layout, tipo, cantidad de autos, piloto y auto por slot) o cada 5 s como latido, lee los acks y refresca la ventana. `CONFIG_OVERRIDES` permite que las pruebas sobrescriban `config.ini`.
- `lt/lector.py`: el **único** módulo que puede importar `ac` y `acsys` (lectura de datos, logs y primitivas de interfaz). Envuelve cada llamada a la API para que una función ausente o un error produzcan `null`. Lee el tipo de sesión de la memoria compartida `acpmf_graphics` y informa `-1` hasta que `packetId` avance (datos viejos de una sesión anterior).
- `lt/emisor.py`: codificador JSON ASCII escrito a mano (`a_json`, `Crudo` para fragmentos ya codificados), socket UDP no bloqueante, partición de paquetes en datagramas de hasta `max_bytes` con `parte` y `partes` (cada parte repite los campos de cabecera y tiene su propio `seq`) y lectura de acks.
- `lt/config.py`: lee `config.ini` (`clave=valor`), genera la clave aleatoria `sala` de 128 bits la primera vez y la guarda en `%APPDATA%\LiveTiming\sala.txt`, arma el link (`link_base` más el prefijo de la clave) y escribe `link.txt`.
- `lt/ventana.py`: ventana de estado dentro del juego, dibujada a través de `lector`.

El protocolo UDP (tipos `sesion`, `timing` y `ack`, campos, unidades, convenciones de `null` y 0) está documentado en el `README.md` de la app y en la spec: mantenerlos sincronizados al cambiarlo. Las reglas del backend (creación de salas, detección de vueltas, cálculo de gaps, PIN, límites) están en la sección «Reglas del backend» de la spec.

Diferencias conocidas entre la spec y el código: el PIN de emparejamiento que llega en el ack es de la V2 (rama 16): ni el backend lo manda ni la app lo lee todavía. Ver «Mejoras pendientes de la app» en la spec.

Distribución: armar el zip de `apps/python/LiveTiming/` para Content Manager solo con los archivos versionados (nunca una clave de sala ni `link.txt`), con `diagnostico=0` y el host real.

## Reglas

- Antes de tocar código, leer `Docs/constitucion.md`, `MEMORY.md` (cómo trabajar, pendientes y hecho; actualizarlo al terminar cada tarea) y la spec activa. Si el pedido las contradice, avisar y preguntar.
- Backend: un único hilo escribe el estado de las salas; los demás leen la foto inmutable `EstadoSala`. No agregar locks ni otros escritores.
- La clave completa de la sala nunca sale del backend. Los espectadores usan el código y el PIN solo sirve para entrar a una sala.

### Límites: qué no tocar

- La app de Python, que ya está probada dentro de AC, solo se modifica cuando se pida. Los cambios pendientes son los de «Mejoras pendientes de la app» en la spec.
- El formato de los paquetes UDP (campos, tipos, `null`, unidades). Cambiarlo rompe la app. Cualquier cambio de protocolo se acuerda antes y se actualiza en la spec y en el `README.md` de la app.
- `stdlib64/_socket.pyd` y cualquier otro binario del repo.
- Los documentos de `Docs/` y la spec, salvo que el pedido sea editarlos.
- No subir claves de sala reales ni `link.txt`.

### Qué no agregar sin preguntar

- Dependencias nuevas (librerías de Java, paquetes de npm, módulos de Python).
- Base de datos, login, usuarios, campeonatos, ligas, OBS, telemetría completa o un plugin UDP en el servidor de AC: están fuera de alcance.
- Clases, capas o interfaces que no respondan a una pieza de «Reglas del backend» de la spec.
- Funciones de V2 (mapa de pista, sectores) mientras no se pidan.

## Al terminar cualquier tarea

### Verificación obligatoria

1. Si se tocó la app de Python, correr siempre `python -m unittest discover -s tests` y `python tests/check_py33.py`, y además `tests/listener.py` junto con `tests/correr_app.py` para comprobar que los paquetes lleguen sin pérdidas ni inválidos.
2. Si se tocó el backend o el frontend, correr sus tests (ver «Test»).
3. Informar el resultado real: qué se ejecutó y si pasó. No decir «listo» sin haberlo corrido.
4. Si no se pueden ejecutar (falta el entorno, el test no existe o falla algo ajeno), decirlo con claridad y no dar la tarea por verificada.
5. Si el cambio altera el comportamiento descrito en la spec, avisarlo para actualizar el documento.

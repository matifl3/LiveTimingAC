# Constitución del proyecto Live timing AC

Principios innegociables. Cada uno dice cómo se verifica. Para romper uno hay que cambiar
este documento antes, explicar el motivo y que lo apruebe el responsable del proyecto.

## Stack

1. **Stack cerrado.** Backend: Java 21 y Spring Boot (web, websocket, validation y los starters de test de esos módulos, por ejemplo `spring-boot-starter-webmvc-test`).
   Frontend: Angular, RxJS y un cliente STOMP. App del juego: Python 3.3 con solo la
   librería estándar. Nada más sin aprobación. En el frontend también se permite lo que genera
   `ng new`: sus `devDependencies` y, en `dependencies`, paquetes de soporte como `tslib`.
   *Se verifica:* `pom.xml` y `package.json` solo tienen las dependencias de esta lista.

2. **Un backend, un frontend, un servidor.** Un solo módulo Maven, una sola app Angular y
   el despliegue en un único VPS. Sin microservicios, colas ni caches externas.
   *Se verifica:* hay un único `pom.xml` y no tiene `<modules>`.

3. **Sin abstracciones de más.** No se crean interfaces con una sola implementación, y
   tampoco clases o capas que no respondan a una pieza de la tabla «Reglas del backend»
   de la spec. En el frontend, cada módulo responde a una fila de «Frontend Angular» del plan
   maestro.
   *Se verifica:* en la revisión, cada `interface` tiene 2 o más implementaciones y cada
   clase del backend se puede ligar a una fila de esa tabla.

## Persistencia y consistencia

4. **Todo en memoria.** No hay base de datos, ORM, Redis ni archivos de estado. Si se
   reinicia el backend, se pierden las salas, y eso es lo esperado. El navegador solo
   guarda la última sala en `localStorage`.
   *Se verifica:* buscar `@Entity`, `jakarta.persistence`, `spring-boot-starter-data` y
   `JdbcTemplate` devuelve 0 resultados.

5. **Un solo escritor.** Solo el hilo procesador modifica las salas. Los demás leen la
   foto `EstadoSala`, que es inmutable (records y `List.copyOf`). No se usan locks. Los
   índices y los contadores de límites (por IP, por emisor, espectadores) son mapas
   concurrentes y estructuras atómicas del JDK; los índices los escribe solo el hilo
   escritor.
   *Se verifica:* `EstadoSala` y sus tipos internos son `record`. Buscar `synchronized`
   y `Lock` en el paquete de salas devuelve 0 resultados, y ninguna sala se modifica
   fuera del hilo escritor.

6. **El protocolo UDP es un contrato.** Los campos, tipos y unidades son los de la spec y
   no se renombran. Un cambio se hace a la vez en la spec, en el `README.md` de la app y
   en los fixtures de test.
   *Se verifica:* hay un test de contrato que parsea datagramas reales de la app,
   guardados en `src/test/resources/datagramas/`.

7. **Un dato malo se descarta, nunca se inventa.** `null` es «sin dato» y 0 ms es «sin
   tiempo». Un paquete inválido, de una sala desconocida o viejo se descarta y se cuenta
   en los contadores del log (sin librerías de métricas). No se corrige ni se completa con
   valores supuestos.
   *Se verifica:* cada caso de descarte de la spec tiene su test.

8. **La clave de la sala no sale del backend.** Ni en REST, ni en STOMP, ni completa en
   el log.
   *Se verifica:* un test serializa `EstadoSala` y comprueba que la clave no aparece.

## Tests

9. **Cada regla tiene su test.** Cada regla de «Reglas del backend» de la spec (una
   fila puede tener varias) tiene al menos un test que la nombra (por ejemplo,
   `reiniciaSalaCuandoCambiaElServidor`). Los valores de la spec son exactos y se prueban
   con ese valor.
   *Se verifica:* recorrer cada regla de la tabla y buscar su test.

10. **Un bug se arregla con un test.** Primero se escribe un test que falla y reproduce el
    bug, y después se hace el arreglo.
    *Se verifica:* el commit del arreglo incluye el test.

11. **Tests deterministas.** No dependen de la red real, de la hora real ni de `sleep`.
    El tiempo se inyecta con `Clock`. Un socket en `127.0.0.1` con un puerto que elige el
    sistema (puerto 0) no cuenta como red real; nunca se abre un puerto fijo en los tests.
    *Se verifica:* buscar `Thread.sleep` y `Instant.now()` en `src/test` devuelve 0
    resultados, y en `src/main` solo aparece `Clock`.

12. **Nada entra en rojo.** Antes de integrar un cambio pasan `./mvnw test`,
    `ng test --watch=false` y `python tests/check_py33.py` (código de salida 0), según
    lo que se tocó.
    *Se verifica:* las salidas de lo que corresponde están en verde.

## Idioma

13. **El código está en español.** Clases, métodos, variables, comentarios, logs, commits,
    documentación y textos de la interfaz se escriben en español. Quedan en inglés los
    términos del framework (`Controller`, `Service`, `ack`), las palabras clave del
    lenguaje y los campos del protocolo tal como están en la spec. Cuando llegue ES/EN
    (V2), los textos de la interfaz salen de un solo lugar.
    *Se verifica:* en la revisión no aparecen identificadores propios en inglés.

## App del juego

14. **La app nunca tira el juego.** Python 3.3 con solo la librería estándar, y cada tick
    dentro de `try/except` con log.
    *Se verifica:* `check_py33.py` sale con código 0 (solo detecta sintaxis; las APIs de
    la librería estándar posteriores a 3.3 se revisan a mano) y, tras `listener.py` +
    `correr_app.py`, el resumen del listener no muestra paquetes inválidos (revisión
    manual).

## Git

15. **Ramas.** `main` solo recibe cambios por pull request desde `developer`, y es la
    última instancia: nada se sube directo a `main`. Cada funcionalidad se desarrolla en
    su propia rama, creada desde `developer` (por ejemplo, `feature/gaps-carrera`), y se
    integra en `developer` por pull request.
    *Se verifica:* `main` tiene protección de rama que exige PR, y el historial de
    `developer` muestra cada funcionalidad entrando desde su rama.

## Flujo de trabajo

16. **Leer la memoria antes de ejecutar.** Antes de ejecutar cualquier tarea se lee
    [`MEMORY.md`](../MEMORY.md), en la raíz del repo: cómo se trabaja, qué está pendiente
    y qué se hizo. Al terminar una tarea se actualizan sus secciones «Pendientes» y «Hecho».
    *Se verifica:* en la revisión, el PR de cada rama deja `MEMORY.md` al día con lo que
    hizo esa rama.

# Constitución del proyecto Live timing AC

Principios innegociables. Cada uno dice cómo se verifica. Para romper uno hay que cambiar
este documento antes, explicar el motivo y que lo apruebe el responsable del proyecto.

## Stack

1. **Stack cerrado.** Backend: Java 21 y Spring Boot (web, websocket, validation, test).
   Frontend: Angular, RxJS y un cliente STOMP. App del juego: Python 3.3 con solo la
   librería estándar. Nada más sin aprobación.
   *Se verifica:* `pom.xml` y `package.json` solo tienen las dependencias de esta lista.

2. **Un backend, un frontend, un servidor.** Un solo módulo Maven, una sola app Angular y
   el despliegue en un único VPS. Sin microservicios, colas ni caches externas.
   *Se verifica:* hay un único `pom.xml` y no tiene `<modules>`.

3. **Sin abstracciones de más.** No se crean interfaces con una sola implementación, y
   tampoco clases o capas que no estén en el documento de clases del backend.
   *Se verifica:* en la revisión, cada `interface` tiene 2 o más implementaciones.

## Persistencia y consistencia

4. **Todo en memoria.** No hay base de datos, ORM, Redis ni archivos de estado. Si se
   reinicia el backend, se pierden las salas, y eso es lo esperado. El navegador solo
   guarda la última sala en `localStorage`.
   *Se verifica:* buscar `@Entity`, `jakarta.persistence`, `spring-boot-starter-data` y
   `JdbcTemplate` devuelve 0 resultados.

5. **Un solo escritor.** Solo el hilo procesador modifica las salas. Los demás leen la
   foto `EstadoSala`, que es inmutable (records y `List.copyOf`). No se usan locks.
   *Se verifica:* `EstadoSala` y sus tipos internos son `record`. Buscar `synchronized`
   y `Lock` en el paquete de salas devuelve 0 resultados.

6. **El protocolo UDP es un contrato.** Los campos, tipos y unidades son los de la spec y
   no se renombran. Un cambio se hace a la vez en la spec, en el `README.md` de la app y
   en los fixtures de test.
   *Se verifica:* hay un test de contrato que parsea datagramas reales de la app,
   guardados en `src/test/resources/datagramas/`.

7. **Un dato malo se descarta, nunca se inventa.** `null` es «sin dato» y 0 ms es «sin
   tiempo». Un paquete inválido, de una sala desconocida o viejo se descarta y se cuenta
   en las métricas. No se corrige ni se completa con valores supuestos.
   *Se verifica:* cada caso de descarte de la spec tiene su test.

8. **La clave de la sala no sale del backend.** Ni en REST, ni en STOMP, ni completa en
   el log.
   *Se verifica:* un test serializa `EstadoSala` y comprueba que la clave no aparece.

## Tests

9. **Cada regla tiene su test.** Cada fila de «Reglas del backend» de la spec tiene al
   menos un test que la nombra (por ejemplo, `reiniciaSalaCuandoCambiaElServidor`).
   *Se verifica:* recorrer la tabla de la spec y buscar el test de cada fila.

10. **Un bug se arregla con un test.** Primero se escribe un test que falla y reproduce el
    bug, y después se hace el arreglo.
    *Se verifica:* el commit del arreglo incluye el test.

11. **Tests deterministas.** No dependen de la red real, de la hora real ni de `sleep`.
    El tiempo se inyecta con `Clock`.
    *Se verifica:* buscar `Thread.sleep` y `Instant.now()` en `src/test` devuelve 0
    resultados, y en `src/main` solo aparece `Clock`.

12. **Nada entra en rojo.** Antes de mergear pasan `./mvnw test`,
    `ng test --watch=false` y `python tests/check_py33.py`.
    *Se verifica:* las tres salidas están en verde.

## Idioma

13. **El código está en español.** Clases, métodos, variables, comentarios, logs, commits
    y documentación se escriben en español. Quedan en inglés los términos del framework
    (`Controller`, `Service`, `ack`), las palabras clave del lenguaje y los campos del
    protocolo tal como están en la spec.
    *Se verifica:* en la revisión no aparecen identificadores propios en inglés.

## App del juego

14. **La app nunca tira el juego.** Python 3.3 con solo la librería estándar, y cada tick
    dentro de `try/except` con log.
    *Se verifica:* pasan `check_py33.py` y `listener.py` + `correr_app.py`, sin paquetes
    inválidos.

# MEMORY.md

Memoria de trabajo del proyecto: qué se hizo, qué falta y cómo trabajar. Lo que ya está en `CLAUDE.md`, la constitución o los `tasks.md` no se repite acá: se enlaza.

## Antes de ejecutar cualquier cosa

1. Leer [`Docs/constitucion.md`](Docs/constitucion.md). Sus principios no se negocian: si un pedido los contradice, avisar y preguntar antes de tocar nada.
2. Leer la spec, el plan y las tareas de la rama activa en `Docs/ramas/NN-nombre/`.
3. Revisar las secciones «Pendientes» y «Hecho» de este archivo.

## Cómo trabajar

- **Skills SDD.** Toman las rutas y el comando de tests de este repo (`CLAUDE.md` y esta sección). Uso: `/sdd-implements 05-vueltas T-51`.
- **Validar el backend.** Donde los skills dicen `node --test`, acá se usa `cd backend && ./mvnw test`. Los «Hecho cuando» que piden «falla al agregar temporalmente…» se comprueban metiendo la violación en el proyecto real, corriendo los tests y revirtiendo. Al terminar, `git status` tiene que quedar limpio. Chrome DevTools, con la vista de 375 px, recién se usa en la rama 09 (frontend).
- **Ramas y PRs (C15).** Cada rama sale de `developer` y vuelve a `developer`. El PR se abre siempre con `gh pr create --base developer`, porque `gh` usa `main` por defecto. `main` solo recibe PRs desde `developer`.
- **Una tarea por vez.** Se tilda en el `tasks.md` de la rama recién cuando se cumple su «Hecho cuando» y los tests pasan. Al terminar cada tarea se hace un commit en la rama (`T-NN: descripción`), sin esperar a que lo pidan.

## Pendientes

- [ ] **Siguiente paso:** implementar la rama 09 (`/sdd-implements 09-frontend-sala T-87`).
- [ ] Code review de la rama 08: quedan los hallazgos menores sin arreglar. Antes del despliegue (rama 11), medir el canal de salida del WebSocket (dos clientes con la red colgada podrían frenar a todos). Además: heartbeat 0 declarado por el cliente, `SUBSCRIBE` sin `id`, `@Scheduled` sin scheduler propio, borde del minuto en `LimitadorVentana` y tres tests flojos (`SalaLlenaStompTest` puede colgarse si falla, `EmisorAcksTest` del apagado y `ResumenDeContadoresTest` intermitente).
- [ ] Rama 11: con más de una IPv4 en el VPS, el ack puede salir por otra IP y la app muestra «Sin conexion» (code review de la 07).
- [ ] Rama 05, salto de 201 vueltas o más: con la última pendiente queda una vuelta vieja y falta la `numero - 200` (solo con datos absurdos).
- [ ] Probar dentro de AC qué manda la app al mirar una repetición y al desconectarse un piloto: si `vueltas` baja, el backend borra el historial y los cruces.
- [ ] Probar dentro de AC si `vueltas` y `spline` cambian juntos en la línea y si el `ts` avanza con el juego en pausa (gaps, rama 06).
- [ ] Decidir si un `sesion` válido atrasado, anterior a uno de tipo 3 a 6, puede reactivar la sala. Hoy la reactiva hasta el siguiente `sesion` (5 s como máximo), y cumple la letra de RB-07 y RB-11.
- [ ] Tildar el criterio «La rama entra a `developer` por pull request (C15)» en `Docs/ramas/01-esqueleto-backend/spec.md`. Ya se cumplió con el PR #4.
- [ ] Verificar que `main` tenga activada la protección de rama que exige PR, porque así se verifica C15.
- [ ] Rama 10: `Docs/task.md` dice T-99 a T-104 (6 tareas), pero su `tasks.md` tiene 7. Corregir una de las dos.
- [ ] Rama 10: sumar una tarea para la mejora 6 de la app («validar la clave `sala` al arrancar»), agregada a la spec general en la clarificación de la rama 02.

## Hecho

- **Rama 01 `feature/esqueleto-backend`** (T-01 a T-08, 8 de 8). Spring Boot 4.2.1 con Java 21, `ConfiguracionReloj` (bean `Clock`), `RelojFalso` y tests de constitución de C1, C2, C4, C5 y C11.
  - Validada el 2026-12-21: `./mvnw test` pasa 18 tests con 0 fallos, y las pruebas de mutación de T-05 a T-08 fallan como deben.
  - PR #3: entró directo a `main` por error, salteando `developer`.
  - PR #4: `main` → `developer`, mergeado el 2026-12-22. Corrige lo anterior.
- **Clarificación de la rama 02** (2026-12-22). Se resolvieron los 37 puntos de la revisión QA:
  - Validación completa en «Validación en el backend» de la spec general: cabecera, autos, tamaños y JSON.
  - Límites subidos a 200/s por IP y 60/s por emisor, con el par (`sala`, `emisor`) como clave. Se cambió la decisión 16.
  - Se aceptan datagramas de hasta 2047 bytes; el de 2048 se considera truncado.
  - Puerto configurable, con 0 en los tests; se aclaró en C11 que el loopback no cuenta como red real.
  - La ventana de 1 minuto del limitador pasó a la rama 08 (T-75). En la rama 02, T-19 ahora es la limpieza de claves vencidas.
  - Nuevo contador `autos_descartados` (RNF-8).
- **Rama 02, T-09** (2026-12-22). Seis fixtures de una carrera de 20 autos en `backend/src/test/resources/datagramas/carrera_*.json` (`sesion` en 2 partes y `timing` en 4). La clave generada por la app se reemplazó por la clave de prueba `0123456789abcdef0123456789abcdef`, del mismo largo. Al capturar, la app escribe una clave en `config.ini` y crea `link.txt`: hay que restaurarlos después con `git checkout -- AppPython/apps/python/LiveTiming/config.ini` y `rm AppPython/apps/python/LiveTiming/link.txt`.
- **Rama 02, T-10** (2026-12-22). 18 fixtures más: `practica_*` (tipo 0) y `qualy_*` (tipo 1), capturados con `--velocidad 4` para que traigan `ultima` y `mejor` mayores que 0, y `cambio_*` (`--cambio 6`: layout `junior` y «Piloto Nuevo» en el slot 19, dentro de `cambio_sesion_parte1.json`). Cada escenario tiene un envío completo de `sesion` (2 partes) y uno de `timing` (4 partes). Son 24 fixtures en total.
- **Rama 02, T-11** (2026-12-22). Records `PaqueteSesion`, `PaqueteTiming`, `AutoSesion` y `AutoTiming` en `recepcion`, más la `sealed interface Paquete` con la cabecera común. Solo son primitivos los campos obligatorios (`seq`, `tipo`, `ts` e `i`); todo lo demás admite `null` («sin dato»). `PaquetesTest` comprueba por reflexión que los campos coincidan con el protocolo. `./mvnw test`: 26 tests en verde.
- **Rama 02, T-12 a T-21** (2026-12-22). Rama completa: 149 tests en verde y un commit por tarea.
  - `ParserPaquetes` aplica toda «Validación en el backend»: cabecera, autos, JSON estricto con Jackson 3 (`STRICT_DUPLICATE_DETECTION` y `FAIL_ON_TRAILING_TOKENS`) y largo de textos en caracteres.
  - `LimitadorVentana`: ventana fija de 1 s y limpieza de claves vencidas cada minuto, dentro del propio limitador.
  - `ReceptorUdp` es un `SmartLifecycle`: puerto `livetiming.udp.puerto` (9600 por defecto), 200/s por IP antes de los filtros y 60/s por (`sala`, `emisor`) después de parsear. Por ahora entrega el paquete a un destino vacío; la rama 03 lo conecta a la cola.
  - `src/test/resources/config/application.properties` fija el puerto en 0 para todos los `@SpringBootTest` (C11).
  - T-17 se hizo antes que T-14 porque el parser necesita los contadores.
  - Prueba manual de T-20: con el backend real y `correr_app.py` durante 12 s, el resumen del cierre dio `recibidos=100 invalidos=0`.
- **Cierre de la rama 02** (2026-12-22). Validada contra su spec (149 tests en verde y prueba manual de T-20 con `invalidos=0`) e integrada a `developer` con el PR #7 (C15).
- **Clarificación de la rama 03** (2026-12-22). Resueltos los 30 puntos de la revisión QA en la spec general, la spec, el plan y las tareas de la rama 03, y las ramas 07 y 08. Decididos por el usuario: el límite de 5 salas por IP cuenta todas las salas existentes; un nombre de piloto vacío conserva el historial; con un tipo 3 a 6 se ignoran los `timing` de la sala. Cambió una regla previa: el reinicio se evalúa con la primera parte que llega de cada ronda, no con la parte 0.
- **Rama 03, T-22** (2026-12-22). Paquete `salas`: `sealed interface Evento` con los records `PaqueteRecibido` (paquete e `InetSocketAddress` de origen) y `Tick`. `./mvnw test`: 151 tests en verde.
- **Rama 03, T-23** (2026-12-22). `ProcesadorPaquetes` con `ArrayBlockingQueue` de 10 000 e hilo `hilo-escritor`; `procesar` está separado para los tests. Un error en un evento se loguea y el hilo sigue. Todavía no es un bean ni está conectado al receptor (T-46). `./mvnw test`: 155 tests en verde.
- **Rama 03, T-24** (2026-12-22). `ProcesadorPaquetes` descarta los `timing` con 8000 eventos o más en la cola y suma `timing_cola`; `sesion` y `Tick` nunca se descartan. `./mvnw clean test`: 157 tests en verde. Si fallan tests con «Unresolved compilation problem», el IDE está compilando en `target/`: usar `clean`.
- **Rama 03, T-25** (2026-12-22). `Sala` (clave y código) y `RegistroSalas.salaPara`: solo un `sesion` de clave nueva crea la sala; un `timing` desconocido suma `sala_desconocida`. El procesador todavía no usa el registro. `./mvnw clean test`: 159 tests en verde.
- **Rama 03, T-26 a T-46** (2026-12-22). Rama completa, con un commit por tarea: índice por clave y código, límites (200 salas, 5 por IP, código duplicado, 12 h), plantel, rondas de `sesion`, emisor, reinicio, tipos no soportados y receptor conectado al hilo escritor. `./mvnw clean test`: 204 tests en verde. Prueba manual de T-46: `recibidos=100 aceptados=100 invalidos=0`.
- Un `timing` con `autos: []` se rechaza y se cuenta como `auto_sin_plantel`; la spec no define su contador.
- **Validación de la rama 03** (2026-12-22). Se agregó `ReceptorASalasTest`, que prueba receptor → hilo escritor → sala con un datagrama real. 205 tests en verde.
- **Cierre de la rama 03** (2026-12-22). Integrada a `developer` con el PR #9 (C15).
- **Clarificación de la rama 04** (2026-12-22). Resueltos los 24 puntos de la revisión QA en RB-12, el plan y las tareas de la rama 04, y RB-14 (rama 06). Decididos por el usuario: un desconectado sin nombre se muestra al final con el último que tuvo; un -1 pasajero mantiene el último tipo confirmado; los desconectados llevan número de posición.
- **Rama 04, T-47 a T-50** (2026-12-22). `Clasificador.clasificar(sala)` devuelve las filas (auto, posición, nombre y `EstadoAuto`) según RB-12; `Auto` guarda la hora de su mejor vuelta. Todavía no lo llama nadie: lo usa la foto de la rama 07, desde el hilo escritor. `./mvnw clean test`: 219 tests en verde.
- **Validación de la rama 04** (2026-12-22). Cumple RB-12; 219 tests en verde. Las cláusulas sin test se probaron con un test temporal.
- **Cierre de la rama 04** (2026-12-22). Integrada a `developer` con el PR #10 (C15).
- **Guías y CI** (2026-12-22). `.github/workflows/ci.yml` (tests del backend con JDK 21 y `check_py33.py`), `backend/mvnw` marcado como ejecutable, `CLAUDE.md` al día y skills `/sdd-*` corregidos (copia de los anteriores en `~/.claude/backups/skills-sdd-2026-12-22`).
- **Clarificación de la rama 05** (2026-12-22). Resueltos los 31 puntos de la revisión QA en RB-13 (spec general), la spec, el plan y las tareas de la rama 05 y el plan maestro. Decididos por el usuario: la rama se hace aunque el MVP no consuma el historial; si `ultima` no cambia en 2 s la vuelta queda sin tiempo; una baja de `vueltas` borra el historial solo si la confirman dos `timing` seguidos. Riesgo aceptado: si el piloto nuevo manda `timing` antes que su `sesion`, esa vuelta se anota al anterior y se borra con el cambio.
- **Rama 05, T-51 a T-55** (2026-12-22). `HistorialVueltas` (RB-13, RNF-3), uno por `Auto`, con un commit por tarea. Todavía no lo lee nadie fuera de los tests. `./mvnw -B clean test`: 233 tests en verde.
- **Validación de la rama 05** (2026-12-22). Cumple RB-13 y el tope de 200 vueltas; `./mvnw -B clean test` con 233 tests en verde. Las cláusulas sin test propio se probaron con un test temporal en una copia del backend.
- **Revisión de la rama 05** (2026-12-22). `/code-review max` sin hallazgos importantes. Se arregló que un datagrama repetido confirmaba una baja de `vueltas` (RB-13 ahora exige otro `ts`) y se completaron los tests flojos. No se sumó el `@Timeout` sugerido para el salto enorme porque dependería de la hora real (C11). `./mvnw -B clean test`: 237 tests en verde.
- **Clarificación de la rama 06** (2026-12-22). Resueltos los 35 puntos en RB-14, la spec, el plan y las tareas de la rama 06 y el plan maestro. Decididos por el usuario: líder y «el de adelante» salen del orden de la tabla, el gap queda fijo entre mini-sectores y no hay gaps hasta completar 1 vuelta. El resto, propuesto por Claude y aprobado.
- **Cierre de la rama 05** (2026-12-22). Integrada a `developer` con el PR #15 (C15).
- **Rama 06, T-56** (2026-12-22). `CalculadorGaps.registrarCruces`, llamado en cada `timing` aplicado, con los records `Cruce` y `Muestra`. Hasta T-57 un salto grande de `vueltas` recorre todos sus bordes. `./mvnw -B clean test`: 241 tests en verde.
- **Rama 06, T-57** (2026-12-22). No registran cruces los retrocesos, el repaso de lo recorrido, los avances de más de 0,1 de vuelta, las muestras sin dato ni las bajas aisladas. `./mvnw -B clean test`: 245 tests en verde.
- **Rama 06, T-58** (2026-12-22). `CalculadorGaps.calcular(filas, tipo)` devuelve un `Gap` por fila del clasificador; todavía no lo llama nadie (rama 07). `./mvnw -B clean test`: 249 tests en verde.
- **Rama 06, T-59 a T-61** (2026-12-22). Doblados, sin gaps hasta completar 1 vuelta, diferencia de `mejor` en práctica y qualy y nada sin tipo confirmado. Con esto la rama tiene sus 6 tareas. `./mvnw -B clean test`: 255 tests en verde.
- **Revisión de la rama 06** (2026-12-22). Arreglados los hallazgos 1 (retroceso sobre la línea), 4 (spline 1.0), 6 y 7 (tests) de `revision.md`, cada test nuevo de 6 y 7 comprobado con una mutación. `./mvnw -B clean test`: 262 tests en verde. Después, el hallazgo 5: en el simulador toda la grilla larga detrás de la línea. `check_py33.py` sin problemas y `listener.py` + `correr_app.py --tipo 2` sin paquetes perdidos ni inválidos. El 8 quedó anotado como T-65b en la rama 07. El 2 quedó cubierto descartando los saltos de casi una vuelta (264 tests en verde), sin probar en AC. El 3 (pausa offline) quedó como límite aceptado, decidido por el usuario: `revision.md` está cerrado.
- **Validación de la rama 06** (2026-12-22). `./mvnw -B clean test`: 264 tests en verde y `check_py33.py` sin problemas. De 16 cláusulas de RB-14 rotas a propósito, los tests detectan 15. Veredicto: faltaban aclarar en RB-14 los saltos de casi una vuelta, dos tests y el PR. Los dos primeros quedaron hechos (266 tests en verde).
- **Rama 07, T-62** (2026-12-22). `EstadoSala` y `AutoEstado` en el paquete `publicacion`; `EstadoAuto` pasó a público. El PR #17 (rama 06) ya está mergeado y C15 tildado. `./mvnw -B clean test`: 270 tests en verde.
- **Clarificación de la rama 07** (2026-12-22). Resueltos los 27 puntos de la revisión QA en la spec general, la spec, el plan y las tareas de la rama 07 (suma T-65c y T-69b), el plan maestro y las ramas 08 y 09. El usuario aprobó las respuestas propuestas. Lo que más cambia: STOMP publica comparando fotos (sin `version`), el interceptor de seguridad entra en la 07 porque el broker simple acepta comodines y envíos de clientes, y al cambiar de piloto se descarta su último `timing`.
- **Rama 07, T-63 a T-74** (2026-12-23). Estado de la sala, foto por REST y STOMP, `Tick`, borrado a los 10 minutos y acks. La foto la arma `Sala`, no `PublicadorEstado`. `./mvnw -B clean test`: 304 tests en verde. T-74 con el jar y `correr_app.py`: sala `activa` con 20 autos, gaps cargados y la ventana Conectado. `correr_app.py` escribe la clave en `config.ini` y crea `link.txt`: restaurarlos siempre antes de commitear.
- **Code review de la rama 07** (2026-12-23). 12 hallazgos; arreglados en la 07 el origen de `/ws` detrás del proxy (`livetiming.origen-publico`), el orden de las fotos, los errores de ack al apagar, el log de sala borrada y los huecos de tests. Suscripciones sin límite y heartbeats quedan para la 08. `./mvnw -B clean test`: 308 tests en verde.
- **Validación de la rama 07** (2026-12-23). `./mvnw -B clean test`: 308 tests en verde y T-74 repetida con el jar. Corregido el mismo día (309 tests en verde); falta solo el PR. Se había encontrado: la matriz del plan pide `maximoUnAckPorSegundoPorEmisor`, renombrado a `...PorSalaYEmisor` (C9); ningún test cubre que `mejorGlobal` incluya a los desconectados (RC); y la spec no menciona `livetiming.origen-publico`.
- **Clarificación de la rama 08** (2026-12-23). Resueltos los 32 puntos de la revisión QA en la spec general, el plan maestro y las ramas 08, 09 y 11 (suma T-78b y 4 contadores). Decididos por el usuario: los espectadores cuentan por código, «sala llena» muestra el mensaje y reintenta cada 10 s, y el límite REST queda en 60. El resto, propuesto por Claude.
- **Cierre de la rama 07** (2026-12-23). Integrada a `developer` con el PR #19 (C15). La CI corrió los tests con JDK 21 y pasó.
- **Rama 08, T-75** (2026-12-23). `LimitadorVentana` con largo configurable y 60 pedidos por minuto por IP en `/estado`, con 429 sin cuerpo y `limitados_rest` (RB-17, RNF-9). `./mvnw -B clean test`: 312 tests en verde.
- **Rama 08, T-76** (2026-12-23). El límite REST usa el último valor de `X-Forwarded-For`, solo si la conexión llega por loopback (RB-20). Los nombres nunca se resuelven por DNS. `./mvnw -B clean test`: 315 tests en verde.
- **Rama 08, T-76b** (2026-12-23). La entrada del WebSocket usa un solo hilo (D18), así no quedan suscripciones huérfanas y el rechazo sigue saliendo como `ERROR`. Elegido por el usuario tras medirlo con 3000 clientes. `./mvnw -B clean test`: 316 tests en verde.
- **Rama 08, T-77 a T-80** (2026-12-23). Tope de 3 espectadores por código (`ControlEspectadores`), heartbeats de 10 s, resumen de contadores cada 60 s desde el `Tick`, `errores_escritor` y `suscripciones_rechazadas`. Con esto la rama tiene todas sus tareas. `./mvnw -B clean test`: 331 tests en verde. Medido aparte: una conexión muerta libera su lugar a los 38,7 s; un cliente que declara heartbeat 0 no vence mientras siga conectado.
- **Code review de la rama 08** (2026-12-23). Arreglados: una sesión ya cerrada podía ocupar un lugar para siempre (Spring sigue procesando sus tramas), la carrera entre el cierre y la suscripción, `DISCONNECT` con el socket abierto no liberaba el lugar y el test de comodines no podía fallar. `./mvnw -B clean test`: 334 tests en verde.
- **Clarificación de la rama 09** (2026-12-23). Resueltos los 38 puntos de la revisión QA en la spec general, la constitución (C1 y C3), el plan maestro y la rama 09 (suma T-83b, T-89b, T-89c y T-98b; depende también de la 08). Todo propuesto por Claude y aprobado por el usuario: ruta `/s/{código}`, refresco por REST cada 10 s, dos líneas por auto en el celular y `ng test` en la CI.
- **Rama 09, T-81** (2026-12-23). App Angular 21 (la LTS; la 22 es la activa) en `frontend/`, con `@stomp/stompjs` y `constitucion.spec.ts` (C1). Se quitó el `.vscode/mcp.json` que genera `ng new`. `ng test --watch=false`: 3 tests en verde. `npm audit` marca avisos solo en `devDependencies`.
- **Validación de la rama 08** (2026-12-23). Cumplida. `./mvnw -B clean test`: 334 tests en verde; 11 reglas rotas a propósito en una copia y las 11 detectadas. Contra el servidor real: 429 en el pedido 61, la cuarta conexión recibe `sala_llena` y se cierra, las conexiones mudas se liberan a los 38,4 s y el resumen de contadores sale. Sin test automático: el cierre de la cuarta conexión y el máximo de 40 s. Con el tope de espectadores roto, `SalaLlenaStompTest` se cuelga en vez de fallar.
- **Rama 09, T-82** (2026-12-23). `textos.ts` con los textos de la interfaz; `textos.spec.ts` falla si una plantilla tiene texto escrito a mano. `ng test --watch=false`: 6 tests en verde.
- **Rama 09, T-83** (2026-12-23). `estado-sala.ts` con `EstadoSala`, `AutoEstado` y `RespuestaSala` (con la sala inactiva llega solo `estado`). `ng test --watch=false`: 9 tests en verde.
- **Rama 09, T-83b** (2026-12-23). Ruta `/s/{código}` en `PantallaSala`; cualquier otra URL o código muestra «link inválido» sin pedidos. `ng test --watch=false`: 18 tests en verde.
- **Rama 09, T-84** (2026-12-23). `formatos.ts` con `formatearTiempo` (`m:ss.mmm`; null y 0 son `—`). `ng test --watch=false`: 25 tests en verde.
- **Rama 09, T-85** (2026-12-23). `formatearGap`: segundos con un decimal y «+N vueltas» si está doblado. `ng test --watch=false`: 32 tests en verde.
- **Rama 09, T-86** (2026-12-23). `ServicioSala` pide la foto por REST y la guarda en `foto` y `problema`; `PantallaSala` ya muestra «cargando», «link inválido» y «sin conexión». Los tests con un pedido pendiente usan `detectChanges()`, porque `whenStable()` no resuelve. `ng test --watch=false`: 44 tests en verde.
- **Rama 09, T-87** (2026-12-23). `ServicioSala` se suscribe solo si la sala existe, reemplaza la foto con cada mensaje y cierra al llegar `inactiva`. `stomp-falso.ts` es el doble de los tests. `ng test --watch=false`: 48 tests en verde.
- **Rama 09, T-88** (2026-12-23). Reintenta cada 3 s y, pasado un minuto, cada 10 s; el minuto se reinicia al conectar. Vale también tras un 5xx o un 429. `ng test --watch=false`: 53 tests en verde.
- **Rama 09, T-89** (2026-12-23). Tras un corte conserva la foto, muestra «sin conexión» y repite REST y suscripción. Un pedido o conexión sin respuesta en 10 s se da por perdido. `ng test --watch=false`: 56 tests en verde.
- **Rama 09, T-89b** (2026-12-23). Heartbeats de 10 s en los dos sentidos con `TickerStrategy.Worker`. `ng test --watch=false`: 57 tests en verde.
- **Rama 09, T-89c** (2026-12-23). Refresca por REST cada 10 s y al volver a la pestaña; descarta la respuesta si antes llegó una foto por STOMP. `ng test --watch=false`: 63 tests en verde.
- **Rama 09, T-90** (2026-12-23). Con `sala_llena` cierra, reintenta cada 10 s sin sacar el mensaje y lo da por aceptado al llegar una foto o a los 2 s. `ng test --watch=false`: 67 tests en verde.
- **Rama 09, T-91** (2026-12-23). Cabecera con pista, layout, tipo y estado; la plantilla pasó a `pantalla-sala.html`. `pantalla-falsa.ts` arma la sala en los tests. `ng test --watch=false`: 76 tests en verde.
- **Rama 09, T-92** (2026-12-23). Tabla con las columnas de RF-3 en orden de `posicion`; «sin pilotos todavía» si no hay autos. `ng test --watch=false`: 80 tests en verde.
- **Rama 09, T-93** (2026-12-23). Desconectados atenuados; `viejo` en gris y cursiva solo con la sala activa. `ng test --watch=false`: 84 tests en verde.
- **Rama 09, T-94** (2026-12-23). `MarcaVuelta`: violeta `◆` para `mejorGlobal` y verde `▲` para `mejorPersonal`. `ng test --watch=false`: 87 tests en verde.
- **Rama 09, T-95** (2026-12-23). Con la sala inactiva muestra «sala no activa, esperando datos». `ng test --watch=false`: 90 tests en verde.
- **Rama 09, T-96** (2026-12-23). Test de que un nombre con HTML se muestra tal cual; comprobado que falla con `innerHTML`. `ng test --watch=false`: 91 tests en verde.
- **Rama 09, T-97** (2026-12-23). En menos de 600 px cada auto ocupa dos líneas. Medido en Chrome a 360 px con nombres de 64 caracteres: sin scroll horizontal. `ng test --watch=false`: 91 tests en verde.

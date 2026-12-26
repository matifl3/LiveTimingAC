# Tareas: Entrada sin link

**Rama:** `feature/entrada-sin-link`  
**Depende de:** [09](../09-frontend-sala/) y [10](../10-app-python-mejoras/); solo la T-193 espera a la T-154 de la [15](../15-fin-de-sesion/)  
**Tareas:** T-175 a T-196  
**Cubre:** RF-1 a RF-19 · otros: RNF-1 a RNF-7, C3 a C6, C8, C9, C11 a C14  
**Ver también:** [Spec](spec.md) · [Plan](plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos, salvo la que se hace dentro del juego. Se tilda cuando se cumple su línea «Hecho cuando». Los tests se escriben primero. App: `python -m unittest discover -s tests` y `python tests/check_py33.py` en `AppPython/`. Backend: `./mvnw -B clean test` en `backend/`. Frontend: `npx ng test --watch=false` en `frontend/`.

Van en orden: el **A** pone el PIN en el ack y en la ventana, el **B** suma las dos consultas, el **C** es la página y el **D** cierra. Ninguno espera a la prueba dentro de AC, salvo la T-193.

## A. PIN en el ack

- [ ] **T-175** `listener.py` manda un PIN fijo en el ack, `--sin-pin` imita a un backend viejo, y el `README.md` de la app documenta el campo `pin`.
  *Cubre:* RF-14, C6. *Hecho cuando:* con `correr_app.py`, el listener responde `"pin":"012345"` y, con `--sin-pin`, el ack de hoy; en los dos casos la app llega a Conectado sin paquetes inválidos ni perdidos; y el `README.md` y la spec general describen el mismo campo.
- [ ] **T-176** `lt/emisor.py` guarda el PIN del último ack válido.
  *Cubre:* RF-14, RNF-3, RNF-7, C14. *Hecho cuando:* `test_pin.py` pasa con `012345`, sin el campo, número en vez de texto, 5 y 7 dígitos y dígitos que no son ASCII; un ack sin PIN válido borra el anterior e igual cuenta como ack; y un ack descartado no cambia el PIN.
- [ ] **T-177** Línea «PIN: 012345» en la ventana, debajo del link.
  *Cubre:* RF-14, RNF-3. *Hecho cuando:* `test_pin.py` muestra el PIN con conexión y `—` sin conexión, sin PIN y antes del primer ack; al volver la conexión reaparece con el primer ack; «link temporal» queda un renglón más abajo, sin taparse; y el `README.md` nombra la línea.
- [ ] **T-178** `Direcciones`: la IP del navegador, que sale de `ControladorEstado`, y la red de una IP.
  *Cubre:* RF-1, RF-17, RNF-4, RB-20, RB-30. *Hecho cuando:* `DireccionesTest` pasa con IPv4 igual y distinta, IPv4 dentro de IPv6, la misma /64 y otra, `127.x` y `::1` como «local», y un texto que no es una IP, que no tiene red ni consulta el DNS; y los tests de `X-Forwarded-For` siguen en verde.
- [ ] **T-179** PIN en `Sala`, elegido por `RegistroSalas` al crearla (RB-28).
  *Cubre:* RF-13, C11. *Hecho cuando:* `RegistroSalasTest` pasa, con el azar inyectado, con un PIN que empieza con 0, uno repetido que se vuelve a sortear, un reinicio que lo conserva y una sala borrada y recreada que recibe otro; y el log de «Sala creada» no lo escribe.
- [ ] **T-180** El ack lleva el PIN de su sala, y la IP sale de los mensajes de error de `EmisorAcks` y `ReceptorUdp`.
  *Cubre:* RF-14, RNF-1. *Hecho cuando:* `EmisorAcksTest` y `ProcesadorPaquetesTest` pasan con dos salas que reciben cada una el suyo, con los ceros de adelante; el tope de un ack por segundo no cambia; un error al enviar o al procesar no escribe la IP; y con el backend real y `correr_app.py` la ventana muestra el PIN.

## B. Consultas

- [ ] **T-181** `SalaCercana` y `Entradas`, armadas en cada `Tick` y publicadas antes que las fotos.
  *Cubre:* RF-1, RF-11, RF-15, RB-29, RB-30, C5. *Hecho cuando:* `EntradasTest` pasa con salas activa y sin datos, que están en la lista; finalizada, que no está pero se encuentra por PIN; borrada, que no está en ningún lado; dos en la misma red, ordenadas por código; y un cambio de IP del emisor. `piloto` queda en `null` hasta la T-193.
- [ ] **T-182** `GET /api/red/salas`.
  *Cubre:* RF-1, RF-11, RNF-1, RNF-4, C8. *Hecho cuando:* `ControladorEntradaTest` pasa con lista vacía, una y dos salas, otra red, y 429 en el pedido 61 sin gastar el cupo de `/estado`; y la respuesta solo tiene `codigo`, `piloto`, `pista`, `tipo` y `autos`.
- [ ] **T-183** `POST /api/pin` con sus dos límites y los contadores `pin_fallidos` y `pin_limitados`.
  *Cubre:* RF-15 a RF-18, RNF-1, RNF-2, RB-29. *Hecho cuando:* los tests pasan con 200, 404 y 400; el quinto intento por red pasa y el sexto da 429, aunque el PIN sea correcto; el 50 en total pasa y el 51 no; un rechazo por red no gasta del total; al minuto se puede de nuevo; cada contador sube solo en su caso; y ni la respuesta ni el log tienen la clave, el PIN o la IP.

## C. Página

- [ ] **T-184** `entrada.ts`: `decidir`, `limpiarPin` y `linkDeSala`, y el tipo `SalaCercana`.
  *Cubre:* RF-1, RF-8, RF-15. *Hecho cuando:* `entrada.spec.ts` pasa con las cinco ramas de RF-1 y la recordada activa, sin datos, finalizada e inactiva; un PIN con espacios, con ceros adelante, de 5 y 7 dígitos y con letras; y un link sin `?piloto=N` ni `?red=1`.
- [ ] **T-185** `sala-recordada.ts`: leer y guardar la última sala.
  *Cubre:* RF-4, RF-6, C4. *Hecho cuando:* `sala-recordada.spec.ts` pasa al guardar, reemplazar, leer un valor inválido y con un navegador que no deja leer o escribir.
- [ ] **T-186** `pantalla-inicio` en `/inicio`: qué es el sitio, «Soy piloto» y la descarga.
  *Cubre:* RF-9, RF-12, RNF-6. *Hecho cuando:* `pantalla-inicio.spec.ts` muestra los textos de la spec, tomados de `textos.ts`; el botón de descarga solo si el `HEAD` da 200 con tipo `zip`, y «descarga disponible próximamente» con 404, con `index.html` en su lugar y sin red; y otra dirección desconocida sigue en «link inválido».
- [ ] **T-187** Campo del PIN en el inicio.
  *Cubre:* RF-15 a RF-17. *Hecho cuando:* los tests muestran que un PIN bueno entra a la sala sin la marca de red; que con menos o más de 6 dígitos avisa y no pide nada; «PIN incorrecto», «demasiados intentos, esperá un minuto» y «no se pudo comprobar el PIN», cada uno con lo escrito a la vista y ligado al campo; y que Enter envía.
- [ ] **T-188** «Salas de tu red», «Volver a tu sala» y «sin conexión» en el inicio.
  *Cubre:* RF-2, RF-10, RF-11. *Hecho cuando:* los tests pasan sin salas, con una y con dos; con `—` en los datos que faltan; con la recordada señalada como «tu sala» y sin el enlace repetido, o con el enlace si no está en la lista; con la actualización a los 10 s, que se corta al salir de la pantalla; con una que falla y conserva la lista; y con el primer pedido fallido, que muestra «sin conexión» y «Reintentar» hacia la página principal.
- [ ] **T-189** `pantalla-entrada` en la dirección raíz.
  *Cubre:* RF-1 a RF-3. *Hecho cuando:* `pantalla-entrada.spec.ts` pasa con cada destino de RF-1; con `?red=1` solo si se entró por red; con error, 429 y una demora de más de 3 s, que van a la recordada o al inicio; con «buscando tu sala» mientras decide; y volver atrás no redirige de nuevo.
- [ ] **T-190** `pantalla-sala` recuerda la sala.
  *Cubre:* RF-4, RF-5. *Hecho cuando:* `pantalla-sala.spec.ts` muestra que la recuerda al entrar, también inactiva o llena; que con un link inválido o con `?red=1` no guarda ni borra nada; y que seguir a un piloto conserva la marca y tampoco la guarda.
- [ ] **T-191** `barra-sala`: «Ir al inicio» y «Copiar link» en todos los estados de la sala.
  *Cubre:* RF-7, RF-8. *Hecho cuando:* `barra-sala.spec.ts` y `pantalla-sala.spec.ts` muestran la barra cargando, activa, inactiva, llena, sin conexión y con «Sesión anterior» a la vista; con link inválido, solo «Ir al inicio»; «link copiado» se anuncia a los lectores de pantalla; y sin permiso para copiar, o sin `navigator.clipboard`, aparece el link en un campo ya seleccionado.
- [ ] **T-192** «Entraste por tu red» y «Volver a tu sala» en la barra.
  *Cubre:* RF-19. *Hecho cuando:* los tests muestran el aviso solo con `?red=1`, y el enlace solo si hay otra sala recordada; y al usarlo, sin recargar la página, se abre la recordada, se cierra la conexión con la anterior y la dirección queda sin `red` ni `piloto`.

## D. Cierre

- [ ] **T-193** Nombre del piloto en la lista, desde la fila del lugar 0 (**espera a la T-154**).
  *Cubre:* RF-11, C7. *Hecho cuando:* la T-154 confirmó que el auto 0 es el del jugador también online, y `EntradasTest` pasa con el nombre, vacío, ausente, un cambio de piloto y el orden por nombre, con los que no tienen al final. Si no se confirma, no se programa: primero se acuerda el campo `propio` (D10, C6).
- [ ] **T-194** Volcar lo nuevo en los documentos: spec general, plan maestro, `CLAUDE.md` y [rama 11](../11-despliegue/).
  *Cubre:* C3, C6, C9. *Hecho cuando:* la spec general tiene RB-28 a RB-30, los dos pedidos REST, los contadores y el PIN único entre las salas que existen, no solo las activas; cada archivo nuevo tiene su fila en el plan maestro y cada regla su test; `CLAUDE.md` ya no da el PIN como diferencia pendiente; y la rama 11 tiene los cuatro puntos de la sección 9 del plan.
- [ ] **T-195** Prueba de punta a punta en Chrome, con el backend real y el simulador.
  *Cubre:* RNF-1 a RNF-7, C12. *Hecho cuando:* se entra por red, por PIN, por la lista y por la recordada; con dos simuladores de distinta sala aparece la lista; el PIN de la ventana simulada sirve para entrar y la cuarta pestaña por PIN ve «sala llena»; a 360, 600, 1000 y 1280 px no hay scroll horizontal, con nombres de 64 caracteres; el inicio se usa solo con el teclado; ni las respuestas ni el log tienen la clave, el PIN o la IP; `git diff developer` no muestra cambios en `pom.xml` ni en `package.json`; y las tres suites pasan.
- [ ] **T-196** (la hace el usuario) El PIN dentro de AC.
  *Cubre:* RF-14 y los criterios de finalización. *Hecho cuando:* la línea del PIN se lee completa en la ventana, `—` incluido, y con ese PIN se entra a la sala desde otro navegador. Se puede hacer en la misma salida que la T-174.

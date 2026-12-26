# Tareas: Fin de sesión

**Rama:** `feature/fin-de-sesion`  
**Depende de:** [14](../14-datos-carrera/)  
**Tareas:** T-152 a T-174  
**Cubre:** RF-1 a RF-27 · otros: RNF-1 a RNF-7, C3 a C9, C11 a C14  
**Ver también:** [Spec](spec.md) · [Plan](plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos, salvo las dos que se hacen dentro del juego. Se tilda cuando se cumple su línea «Hecho cuando». Los tests se escriben primero. App: `python -m unittest discover -s tests` y `python tests/check_py33.py` en `AppPython/`. Backend: `./mvnw -B clean test` en `backend/`. Frontend: `npx ng test --watch=false` en `frontend/`.

Rehechas el 2026-12-26 con la spec aclarada y el plan nuevo; solo la T-152 estaba hecha. Van en cuatro bloques: el **A** no depende de la prueba dentro de AC y se puede hacer ya; el **B**, el **C** y el **D** esperan a la T-154.

## Prueba dentro de AC (en paralelo con el bloque A)

- [x] **T-152** Diagnóstico de fin de sesión en la app, solo con `diagnostico=1`.
  *Cubre:* las dudas abiertas de la spec, RNF-7. *Hecho cuando:* el log anota, con el `ts`, cada cambio de `RaceFinished`, `vueltas` y `conectado` de cualquier auto junto con su `pos` y `posVivo`; cada 10 s y en cada cambio de sesión, `status`, `session`, `sessionTimeLeft`, `numberOfLaps`, `flag`, `isTimedRace` y `hasExtraLap`; con `diagnostico=0` no escribe nada nuevo; y pasan los tests de la app.
- [ ] **T-153** (la hace el usuario) Correr con el diagnóstico y pasar el `py_log.txt`.
  *Cubre:* las dudas abiertas de la spec. *Hecho cuando:* el log tiene los casos de la tabla de abajo.
- [ ] **T-154** Leer el log, responder las cinco dudas y cerrar D1.
  *Hecho cuando:* cada duda de la spec tiene su respuesta, y la spec, el plan y las tareas que siguen reflejan lo que se vio.

Casos de la T-153. Se pueden hacer en la misma salida que la T-131 y la T-151:

| # | Caso | Responde |
| --- | --- | --- |
| 1 | Carrera corta **por vueltas**, online y con al menos otro piloto, hasta que lleguen todos | Dudas 1, 2 y 3 |
| 2 | Dar la vuelta de enfriamiento y después volver a boxes con ESC | Si `pos`, `posVivo` y `vueltas` cambian después de llegar |
| 3 | Que otro piloto se desconecte después de llegar | Si su dato se conserva |
| 4 | Esperar a que el servidor pase a la sesión siguiente | Duda 5 |
| 5 | Carrera corta **por tiempo** | Dudas 3 y 4 |
| 6 | Una práctica, unos minutos, si se puede también sin límite de tiempo | Duda 3 |
| 7 | Que un piloto abandone y se quede conectado en boxes hasta el final | Si `RaceFinished` queda en falso para él (RF-8) |

Los casos 1 y 5 contra la IA, sin conexión, sirven como primer control, pero no responden la duda 1.

## A. Sesión anterior (no depende de la T-153)

Mientras la app no informe llegadas, una carrera guardada dice «sin datos de llegada» (RF-20). El bloque sirve por sí solo.

- [x] **T-155** `Auto` avisa que bajaron sus vueltas y `Largada.esNuevaLargada`.
  *Cubre:* RF-15, RF-16. *Hecho cuando:* `LargadaTest` pasa con todos en la grilla, todos con bajas confirmadas, un solo auto con baja y nadie más que uno que nunca largó, y los tests de la rama 14 siguen en verde.
- [ ] **T-156** `ResultadoSesion` y `SesionAnterior` (RB-27).
  *Cubre:* RF-16, RF-17, RF-19 a RF-21. *Hecho cuando:* `SesionAnteriorTest` pasa con sesión sin vueltas, borrado de vueltas y borrado de tiempos a los 9999 y 10 000 ms, un desconectado en la tabla y el cierre `sin_datos` en carrera y `null` en qualy.
- [ ] **T-157** Archivar en `Sala` y sumar `anterior` a la foto.
  *Cubre:* RF-16, RF-17, RF-22, RF-23. *Hecho cuando:* los tests de sala pasan con cambio de tipo, de pista y de servidor, nueva largada, tipo no soportado (no archiva) y sala borrada.
- [ ] **T-158** `GET /api/salas/{código}/anterior`.
  *Cubre:* RF-18, RF-23, C8. *Hecho cuando:* `ControladorEstadoTest` pasa con 200, 404 sin resultado, `inactiva`, 400 y 429 con su propio cupo; la clave no aparece; y el resultado se publica antes que la foto que lo anuncia.
- [ ] **T-159** `resultado-anterior`: pedido y tabla.
  *Cubre:* RF-18 a RF-20, RF-26, RNF-3. *Hecho cuando:* `resultado-anterior.spec.ts` pasa con qualy, carrera sin datos de llegada, error, demora de más de 10 s y «Reintentar».
- [ ] **T-160** Botón «Sesión anterior» y su vista en `pantalla-sala`.
  *Cubre:* RF-18, RF-27, RNF-2. *Hecho cuando:* los tests muestran que el botón aparece solo con resultado, cierra panel y feed, y conserva el seguimiento; que un segundo cambio vuelve a pedir, un corte conserva la vista y la sala inactiva o llena la cierra; y con `correr_app.py --cambio` se ve en Chrome a 360 y 1280 px.

## B. Tiempo y vueltas (después de la T-154)

- [ ] **T-161** Leer `termino`, `restante` y `vueltasTotales` en `lt/lector.py`.
  *Cubre:* RF-1 a RF-4, RNF-7. *Hecho cuando:* `test_fin_sesion.py` pasa con negativo, no finito, más de 24 h, sin límite, tipo sin confirmar, `RaceFinished` ausente y memoria compartida no disponible.
- [ ] **T-162** Sumarlos al `timing` y documentarlos en la spec general y en el `README.md` de la app.
  *Cubre:* C6, RNF-6. *Hecho cuando:* `listener.py` con `correr_app.py --autos 64` no muestra paquetes inválidos ni pérdidas y no pasa de 60 por segundo, y un cambio de `restante` no dispara un `sesion`.
- [ ] **T-163** Parser y datagramas de prueba nuevos.
  *Cubre:* RF-3, RNF-5, C6. *Hecho cuando:* pasan los tests con los campos ausentes, en `null`, con otro tipo y fuera de rango, y los datagramas viejos dan el mismo resultado.
- [ ] **T-164** `restanteMs` y `vueltasTotales` en la sala y en la foto (RB-25).
  *Cubre:* RF-1 a RF-5. *Hecho cuando:* `FotoTest` pasa en práctica, carrera por tiempo, por vueltas y sin total; con un `ts` viejo; quietos con la sala sin datos y finalizada; y `null` tras un reinicio.
- [ ] **T-165** Tiempo y vuelta del líder en la cabecera.
  *Cubre:* RF-1 a RF-5. *Hecho cuando:* `formatos.spec.ts` y `cabecera.spec.ts` muestran `23:41`, `1:02:05`, `0:00`, `Vuelta 1 de 20` antes de largar, el tope en el total y nada sin dato.

## C. Bandera y llegadas (después del bloque B)

- [ ] **T-166** Simulador: `--vueltas` y `--duracion`.
  *Cubre:* las pruebas de la rama. *Hecho cuando:* una carrera simulada termina con un doblado, vuelta de enfriamiento, un auto que se va después de llegar y otro que queda en boxes sin llegar; y sin esas opciones se comporta como antes.
- [ ] **T-167** `Llegada` y `Llegadas`: orden y fase (RB-26).
  *Cubre:* RF-6, RF-8, RF-9, RF-13. *Hecho cuando:* `LlegadasTest` pasa con las mismas vueltas, un doblado que cruza antes que el segundo, un segundo que cruzó y todavía no llegó, empate de instante, llegada no vista, otra época, terminada con uno en boxes y vuelta a la pista.
- [ ] **T-168** Gaps en la meta.
  *Cubre:* RF-11, RF-13. *Hecho cuando:* los tests pasan con el ganador, las mismas vueltas, un doblado, la fila anterior con otras vueltas, no vista, sin cruce exacto y otro emisor.
- [ ] **T-169** Fijar el auto al llegar.
  *Cubre:* RF-7, RF-10, RF-14, RF-25. *Hecho cuando:* `LlegadaEnSalaTest` pasa: la última vuelta entra a los 2000 ms y no a los 2001; el enfriamiento no suma vueltas, paradas ni velocidad; no hay incidente; la señal que se retira no deshace la llegada; y las ganadas siguen con el auto desconectado.
- [ ] **T-170** Conservar la fila y borrar las llegadas.
  *Cubre:* RF-12, RF-15, RF-16. *Hecho cuando:* los tests pasan con boxes, desconexión, otro piloto en el lugar (oculto hasta la sesión siguiente), salida del plantel, reinicio y nueva largada después de llegar todos, y con uno solo en boxes que nunca largó no se borra nada.
- [ ] **T-171** `fase`, `ordenSegunJuego` y `llego` en la foto, y el cierre real en `ResultadoSesion`.
  *Cubre:* RF-6 a RF-8, RF-19, RF-20, RF-23, RF-24. *Hecho cuando:* los tests muestran `en_curso`, `bandera`, `terminada` y `null` en práctica; los cierres `terminada` y `sin_terminar`; y los finales `llego`, `en_carrera` y `abandono`, con el auto en boxes antes y después de la bandera.
- [ ] **T-172** La bandera en la página: cabecera, tabla, feed, tendencia y resultado anterior.
  *Cubre:* RF-6 a RF-8, RF-12, RF-14, RF-19, RF-20, RF-24, RF-25. *Hecho cuando:* los tests muestran `llegaron 5 de 18`, «Carrera terminada», el aviso del orden, una fila que llegó y se fue sin atenuar, ningún auto llegado en la barra, `—` en la tendencia y ningún cambio de posición en el feed desde la bandera.

## D. Cierre

- [ ] **T-173** Volcar lo nuevo en la spec general (RB-25 a RB-27, la excepción a RB-12, RB-16, contrato y pantalla), el plan maestro y `Docs/task.md`, y probar de punta a punta en Chrome.
  *Cubre:* C3, C9, C12, RNF-1 a RNF-6. *Hecho cuando:* cada archivo, campo y regla nueva tiene su lugar en los documentos y su test; con el simulador se ven el tiempo, las vueltas, la bandera, el resultado fijo y la sesión anterior; una llegada tarda menos de 1 s en verse; a 360, 600, 1000 y 1280 px, con 64 autos y nombres de 64 caracteres, no hay scroll horizontal; y las tres suites pasan.
- [ ] **T-174** (la hace el usuario) Una carrera completa dentro de AC, con el cambio a la sesión siguiente.
  *Cubre:* los criterios de finalización. *Hecho cuando:* el orden final coincide con el del juego, no cambia cuando los autos vuelven a boxes o se van, y el resultado sigue disponible en la sesión siguiente.

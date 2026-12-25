# Tareas: Fin de sesión

**Rama:** `feature/fin-de-sesion`  
**Depende de:** [14](../14-datos-carrera/)  
**Tareas:** T-152 a T-170  
**Cubre:** RF-1 a RF-23 · otros: RNF-1 a RNF-7, C3 a C8, C11, C13, C14  
**Ver también:** [Spec](spec.md) · [Plan](plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos, salvo las dos que se hacen dentro del juego. Se tilda cuando se cumple su línea «Hecho cuando». Los tests se escriben primero. App: `python -m unittest discover -s tests` y `python tests/check_py33.py` en `AppPython/`. Backend: `./mvnw -B clean test` en `backend/`. Frontend: `npx ng test --watch=false` en `frontend/`.

## Prueba dentro de AC (va primero)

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
| 6 | Una práctica, unos minutos | Duda 3 |

Los casos 1 y 5 contra la IA, sin conexión, sirven como primer control, pero no responden la duda 1.

## App y protocolo

- [ ] **T-155** Leer `termino`, `restante` y `vueltasTotales` en `lt/lector.py`.
  *Cubre:* RF-1 a RF-3, RNF-7. *Hecho cuando:* `test_fin_sesion.py` pasa con negativo, no finito, más de 24 h, tipo sin confirmar, `RaceFinished` ausente y memoria compartida no disponible.
- [ ] **T-156** Sumarlos al `timing` y documentarlos en la spec general y en el `README.md` de la app.
  *Cubre:* C6, RNF-6. *Hecho cuando:* `listener.py` con `correr_app.py --autos 64` no muestra paquetes inválidos ni pérdidas y no pasa de 60 por segundo, y un cambio de `restante` no dispara un `sesion`.
- [ ] **T-157** Simulador: `--vueltas` y `--duracion`.
  *Cubre:* las pruebas de la rama. *Hecho cuando:* una carrera simulada termina con un doblado, vuelta de enfriamiento y un auto que se va después de llegar, y sin esas opciones el simulador se comporta como antes.

## Backend

- [ ] **T-158** Parser y datagramas de prueba nuevos.
  *Cubre:* RF-3, RNF-5, C6. *Hecho cuando:* pasan los tests con los campos ausentes, en `null`, con otro tipo y fuera de rango, y los datagramas viejos siguen dando el mismo resultado.
- [ ] **T-159** Tiempo y vueltas totales en la sala y en la foto (RB-25).
  *Cubre:* RF-1 a RF-5. *Hecho cuando:* los tests muestran `restanteMs` en práctica y en carrera por tiempo, `vueltasTotales` en carrera por vueltas, el último valor en una sala sin datos y `null` tras un reinicio.
- [ ] **T-160** `Llegada` y `Llegadas`: orden y gaps en la meta (RB-26).
  *Cubre:* RF-9, RF-11, RF-13. *Hecho cuando:* `LlegadasTest` pasa con mismas vueltas, un doblado que cruza antes que el segundo, un desconectado sin llegar, llegadas no vistas, sin cruce exacto y con otro emisor.
- [ ] **T-161** Detectar la llegada y congelar el auto.
  *Cubre:* RF-7, RF-10, RF-14. *Hecho cuando:* `LlegadaEnSalaTest` pasa: la última vuelta se acepta hasta 2 s después, el enfriamiento no suma vueltas ni paradas, y no hay incidente.
- [ ] **T-162** Conservar la fila del que llegó.
  *Cubre:* RF-12, RF-15. *Hecho cuando:* los tests pasan con volver a boxes, desconexión, otro piloto en el mismo lugar, salida del plantel, reinicio y nueva largada.
- [ ] **T-163** `fase`, `llegaron` y `llego` en la foto.
  *Cubre:* RF-6 a RF-8, RF-23. *Hecho cuando:* los tests muestran `en_curso`, `bandera` y `terminada`, y `null` en práctica.
- [ ] **T-164** `SesionAnterior` (RB-27).
  *Cubre:* RF-16, RF-17, RF-21, RF-22. *Hecho cuando:* `SesionAnteriorTest` pasa con cambio de tipo, nueva largada, sesión sin vueltas, datos borrados antes del aviso y el borde de 10 s.
- [ ] **T-165** `GET /api/salas/{código}/anterior`.
  *Cubre:* RF-18 a RF-20, RF-23, C8. *Hecho cuando:* los tests pasan con resultado, sin resultado, sala inexistente, código inválido y 429, y la clave no aparece en la respuesta.

## Frontend

- [ ] **T-166** Cabecera y «Llegó» en la tabla.
  *Cubre:* RF-1 a RF-8, RF-12. *Hecho cuando:* los tests muestran `23:41`, `1:02:05`, `0:00`, `Vuelta 12 de 20`, los dos textos de la bandera, nada sin dato, y una fila que llegó y se desconectó sin atenuar.
- [ ] **T-167** Barra de pista, tendencia y feed sin los que llegaron.
  *Cubre:* RF-14. *Hecho cuando:* los tests muestran que no salen en la barra, no tienen tendencia y, desde la bandera, no hay cambios de posición en el feed.
- [ ] **T-168** `resultado-anterior`.
  *Cubre:* RF-18 a RF-20. *Hecho cuando:* `resultado-anterior.spec.ts` pasa: el botón aparece solo si hay resultado, se puede volver, «sin terminar», error con reintento y un segundo cambio de sesión con la vista abierta.

## Cierre

- [ ] **T-169** Volcar lo nuevo en la spec general (RB-25 a RB-27, RB-16, contrato y pantalla), el plan maestro y `Docs/task.md`, y probar de punta a punta en Chrome.
  *Cubre:* C3, RNF-1 a RNF-6. *Hecho cuando:* cada archivo y campo nuevo tiene su lugar en los documentos; con el simulador se ven el tiempo, las vueltas, la bandera, el resultado fijo y la sesión anterior; y a 360, 600, 1000 y 1280 px, con 64 autos y nombres de 64 caracteres, no hay scroll horizontal.
- [ ] **T-170** (la hace el usuario) Una carrera completa dentro de AC, con el cambio a la sesión siguiente.
  *Cubre:* los criterios de finalización. *Hecho cuando:* el orden final coincide con el del juego, no cambia cuando los autos vuelven a boxes o se van, y el resultado sigue disponible en la sesión siguiente.

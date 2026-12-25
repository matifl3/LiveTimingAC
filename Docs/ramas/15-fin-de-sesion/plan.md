# Plan: Fin de sesión

**Rama:** `feature/fin-de-sesion`  
**Ver también:** [Spec](spec.md) · [Tareas](tasks.md) · [Constitución](../../constitucion.md) · [Plan maestro](../../plan.md)

La app suma tres datos al `timing`. El backend detecta las llegadas, fija el resultado y guarda la sesión anterior. La página solo los dibuja. La rama empieza por una prueba dentro de AC: lo que depende de ella está marcado con **(T-153)**.

## 1. Qué ofrece el juego

| Dato | Dónde está | Qué se sabe |
| --- | --- | --- |
| Si un auto terminó | `ac.getCarState(i, acsys.CS.RaceFinished)` | Existe y otras apps (sptracker, SecondMonitor) lo leen para cada auto. Sin probar online (T-153). |
| Tiempo restante | `acpmf_graphics`, `sessionTimeLeft`, `float` en ms, offset 152 | El campo y su lugar en la estructura coinciden con los de otras apps; el offset está calculado a mano (T-153). |
| Total de vueltas | `acpmf_graphics`, `numberOfLaps`, `int`, offset 172 | Igual. Se espera 0 en una carrera por tiempo (T-153). |
| Bandera | `acpmf_graphics`, `flag`, `int`, offset 268; 5 sería la de cuadros | Es solo la del piloto que corre la app. Se registra en la prueba, no se usa. |
| Por tiempo y vuelta extra | `acpmf_static`, `isTimedRace` (596) y `hasExtraLap` (600) | Se registran en la prueba. Solo hacen falta para la alternativa de D1. |

Los offsets salen de la estructura con `wchar` de 2 bytes y alineación de 4.

## 2. Protocolo

Se agrega; no se renombra ni se quita nada (C6).

| Paquete | Campo | Valor |
| --- | --- | --- |
| `timing`, cabecera | `restante` | ms que faltan, entero de 0 a 86 400 000, o `null` |
| `timing`, cabecera | `vueltasTotales` | entero mayor o igual a 0, o `null`; 0 es «sin total» |
| `timing`, cada auto | `termino` | booleano o `null` |

- **En la app:** `restante` negativo se manda como 0; un valor no finito o de más de 24 h, como `null`. Los dos campos de cabecera son `null` mientras el tipo de sesión no esté confirmado, igual que `tipo` en -1.
- **En el backend:** los tres son opcionales. Ausente y `null` son «sin dato», también en la cabecera: es la excepción a «un campo de cabecera ausente hace inválido el paquete», y permite usar una app vieja (RNF-5). Un tipo equivocado o fuera de rango invalida el paquete o descarta el auto, como los demás.
- **Tamaño:** unos 45 bytes por datagrama y 16 por auto. Se mide con 64 autos (RNF-6).

## 3. Archivos

### App (`AppPython/apps/python/LiveTiming`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `lt/lector.py` | se modifica | Lee `RaceFinished`, `sessionTimeLeft` y `numberOfLaps`. La memoria mapeada pasa de 16 a 272 bytes. Diagnóstico de fin de sesión. | RF-1, RF-2, RF-7 |
| `LiveTiming.py` | se modifica | Suma los campos de cabecera al `timing`. No entran en la firma de la sesión. | RF-1, RF-2 |
| `README.md` | se modifica | Campos nuevos (C6). | — |

### Backend (`ac.livetiming`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `recepcion/PaqueteTiming.java`, `AutoTiming.java`, `ParserPaquetes.java` | se modifican | Campos nuevos y su validación. | RF-1 a RF-3 |
| `salas/Llegada.java` | nuevo | `record` con lo que quedó fijo de un auto al llegar. Regla nueva RB-26 (C3). | RF-9 a RF-13 |
| `salas/Llegadas.java` | nuevo | Las llegadas de una sala: detectar, guardar, ordenar y calcular los gaps en la meta. RB-26. | RF-6 a RF-15 |
| `salas/SesionAnterior.java` | nuevo | Guarda el último resultado bueno y lo archiva. Regla nueva RB-27. | RF-16, RF-17, RF-21, RF-22 |
| `salas/Sala.java` | se modifica | Guarda `restante` y `vueltasTotales` (RB-25), engancha lo anterior y suma los campos a la foto. | todos |
| `salas/Auto.java` | se modifica | Corta historial, cruces y datos de carrera del que llegó. | RF-10, RF-14 |
| `publicacion/EstadoSala.java`, `AutoEstado.java`, `PublicadorEstado.java` | se modifican | Contrato nuevo y la copia de la sesión anterior. | RF-1, RF-6, RF-7, RF-18 |
| `publicacion/ResultadoSesion.java` | nuevo | Foto inmutable de la sesión anterior para REST (C5, C8). | RF-18 a RF-20 |
| `publicacion/ControladorEstado.java`, `salas/RegistroSalas.java`, `salas/ProcesadorPaquetes.java` | se modifican | `GET /api/salas/{código}/anterior`. | RF-18, RF-23 |

### Frontend (`frontend/src/app`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `estado-sala.ts`, `formatos.ts`, `textos.ts` | se modifican | Tipos, `formatearRestante` y textos. | RF-1 a RF-8 |
| `pantalla-sala.{html,ts,css}` | se modifican | Cabecera, «Llegó», filas sin atenuar y botón «Sesión anterior». | RF-1 a RF-8, RF-12, RF-18 |
| `resultado-anterior.{ts,html,css}` | nuevo | Pide `/anterior` y dibuja la tabla fija. | RF-18 a RF-20 |
| `barra-pista.ts`, `servicio-seguimiento.ts`, `eventos.ts` | se modifican | Dejar afuera a los que llegaron. | RF-14 |

### Pruebas

| Archivo | Cambio |
| --- | --- |
| `AppPython/tests/fake_ac/ac.py`, `acsys.py`, `correr_app.py` | Opciones `--vueltas N` y `--duracion S`: terminan la carrera, con vuelta de enfriamiento, un doblado y un auto que se va después de llegar. |
| `AppPython/tests/test_fin_sesion.py` | nuevo: conversiones y campos de la cabecera. |
| `backend/src/test/resources/datagramas/` | Datagramas nuevos; los viejos se conservan para RNF-5. |

## 4. Modelo de datos

**`Llegada`** (`record`): `i`, `piloto`, `auto`, `vueltas`, `vista`, `epoca`, `instante` (`ts`), `cruceExacto` (boolean) y `posJuego`. La última, la mejor, el ritmo, las paradas y la velocidad quedan en el `Auto`, que deja de cambiar; si el lugar pasa a otro piloto, o sale del plantel, `Llegadas` se queda con el `Auto` viejo y la sala arma uno nuevo que no se muestra (RF-12).

- `epoca` cuenta los reemplazos de emisor: dos `instante` se comparan solo dentro de la misma.
- `instante` es el cruce de la meta interpolado que ya calcula RB-14. Sin ese cruce vale el `ts` del `timing`: alcanza para ordenar pero no para un gap (`cruceExacto` falso).

**`SesionAnterior`** (una por sala): `actual` (último resultado bueno), `bajaDesde` y `guardada`.

**Foto.** `EstadoSala` suma `restanteMs`, `vueltasTotales` (`null` si es 0 o no es carrera), `fase` (`en_curso`, `bandera`, `terminada`; `null` fuera de carrera), `llegaron` y `anterior` (0 si no hay; sube con cada resultado guardado, para que la página sepa cuándo volver a pedirlo). `AutoEstado` suma `llego`. `restanteMs` va en `null` si hay `vueltasTotales`.

**`ResultadoSesion`:** `codigo`, `numero`, `pista`, `layout`, `tipo`, `fase` y `autos` con `posicion`, `piloto`, `auto`, `vueltas`, `mejor`, `gapLider`, `vueltasDoblado`, `estado` y `llego`.

## 5. Funciones y algoritmo

El tiempo de las llegadas es el `ts` de la app; el del tope de 10 s, el `Clock` (C11).

```
alAplicarTiming(auto, datos, ts):                       # RB-26, solo en carrera
  si el auto ya llegó:
      hasta 2 s de ts después de la llegada: aplicar solo ultima y mejor, con las vueltas de la llegada
      si no: ignorar los datos. Cuenta como aplicado (el paquete lleva su ack)
  si no:
      aplicar como siempre
      si termino = true y vueltas > 0: registrar Llegada
          vista    = antes hubo un timing de este auto con termino = false
          instante = cruce del borde 0 de la vuelta «vueltas» si existe; si no, ts

ordenDesdeLaBandera(filas):                             # RF-9; reemplaza al Clasificador si hay llegadas
  grupo    = 0 si llegó o sigue corriendo; 1 si está desconectado sin llegar
  vueltas  = llegó ? llegada.vueltas : vueltas + 1      # la que está terminando
  clave    = grupo, vueltas descendente, llegó antes que corriendo,
             no vista antes que vista,
             llegadas vistas: epoca, instante, posJuego · no vistas: posJuego
             corriendo: posVivo
             al final, i

gapEnLaMeta(a, b):                                      # RF-11
  si a.vueltas < b.vueltas            -> +N vueltas (solo contra el ganador)
  si misma época y los dos con cruce  -> a.instante - b.instante
  si no                               -> null
los que siguen corriendo usan el cálculo de RB-14; al que llegó se le congelan los cruces

fase: sin llegadas -> en_curso; alguien sigue corriendo -> bandera; si no -> terminada

SesionAnterior.enCadaTick(resultado, ahora):            # RB-27, RF-21
  si nadie completó una vuelta: no tocar «actual», salvo que ya pasaran 10 s de la baja
  si algún piloto de «actual» aparece ahora con menos vueltas:
      si bajaDesde es null: bajaDesde = ahora
      si pasaron menos de 10 s: no tocar «actual»
  si no: bajaDesde = null
  actual = resultado
archivar():                                             # reinicio de sala o nueva largada, antes de borrar
  si «actual» tiene alguna vuelta: guardada = actual; anterior++
  actual = null; bajaDesde = null
```

En práctica y qualy no hay llegadas: el resultado es la tabla por mejor vuelta. Para saber si hubo una vuelta completada se mira `vueltas` > 0.

Frontend, puras: `formatearRestante(ms)` (`m:ss`, `h:mm:ss` desde una hora, hacia arriba al segundo) y `vueltaDelLider(sala)` (`min(vueltas + 1, total)`).

## 6. Interfaz

- **Cabecera:** después del tipo, `23:41`, `Vuelta 12 de 20`, `🏁 Bandera a cuadros · llegaron 5 de 18` o `🏁 Carrera terminada`. El total cuenta a los que llegaron y a los que siguen corriendo.
- **Estado:** `🏁 Llegó` en lugar de «En pista», «Boxes» o «Desconectado».
- **Sesión anterior:** un botón junto a «Eventos». Reemplaza barra, tabla y descarga por `Sesión anterior: Qualy · Monza`, la tabla fija y «Volver a la sesión actual». Mientras tanto la conexión sigue, y si cambia `anterior` se vuelve a pedir. Un error muestra «no se pudo cargar» y un botón para reintentar.

## 7. Decisiones

| # | Decisión | Por qué | Alternativa descartada | RF |
| --- | --- | --- | --- | --- |
| D1 | Detectar la llegada con `RaceFinished` **(T-153)**. | Lo decide el juego: sirve igual por vueltas, por tiempo y con vuelta extra. | **Si solo anda para el auto propio:** la bandera cae cuando un auto alcanza `vueltasTotales` o, por tiempo, cuando el líder cruza la meta con `restante` en 0 (una vuelta más si hay vuelta extra); después llega cada auto que suma una vuelta. Cambia la condición de llegada y suma `vueltaExtra` al protocolo; el resto del plan queda igual. | RF-6, RF-7 |
| D2 | Mandar los datos en `timing`. | El tiempo se ve correr sin que la página lo adivine y no frena durante una pausa. | En `sesion`, cada 5 s: habría que interpolar. | RF-1, RF-5 |
| D3 | Ordenar por la llegada que vio la sala. | La posición en vivo del juego puede cambiar con la vuelta de enfriamiento o al volver a boxes. | Congelar `posVivo` al llegar: un doblado quedaría mal ubicado. | RF-9 |
| D4 | Sesión anterior por REST, con un número en la foto. | Hasta 64 filas que no cambian no viajan dos veces por segundo. | Dentro de `EstadoSala`. | RF-18 |
| D5 | `/anterior` con su propio límite de 60 por minuto por IP. | Igual que `/vueltas`: no deja sin pedidos a la tabla. | Compartir el límite. | RF-18 |
| D6 | Guardar en cada `Tick` el último resultado bueno. | Cuando llega el aviso de cambio, los datos pueden estar borrados. | Copiar la tabla en el reinicio. | RF-21 |
| D7 | Una sola sesión anterior. | Alcanza para ver la qualy durante la carrera y acota la memoria. | Una lista. | RF-16 |

## 8. Tests

- App (`python -m unittest discover -s tests` y `python tests/check_py33.py`, desde `AppPython/`): `test_fin_sesion.py`.
- Backend (`cd backend && ./mvnw -B clean test`): `ParserPaquetesTest` (campos ausentes, `null` y fuera de rango), `LlegadasTest` (orden, doblado, no vista, emisor nuevo y gaps), `LlegadaEnSalaTest` (congelado, 2 s para la última vuelta, desconexión, otro piloto, fase y borrados), `SesionAnteriorTest` (9,9 y 10 s, sin vueltas, nueva largada) y `ControladorEstadoTest`.
- Frontend (`cd frontend && npx ng test --watch=false`): `formatos.spec.ts`, `cabecera.spec.ts`, `tabla.spec.ts`, `resultado-anterior.spec.ts`, `barra-pista.spec.ts`, `servicio-seguimiento.spec.ts` y `eventos.spec.ts`.
- A mano: Chrome de 360 a 1280 px con el simulador (RNF-1, RNF-2) y una carrera completa dentro de AC.

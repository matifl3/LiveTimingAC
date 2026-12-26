# Plan: Fin de sesión

**Rama:** `feature/fin-de-sesion`  
**Ver también:** [Spec](spec.md) · [Tareas](tasks.md) · [Constitución](../../constitucion.md) · [Plan maestro](../../plan.md)

La app suma tres datos al `timing`. El backend detecta las llegadas, fija el resultado y guarda la sesión anterior. La página los dibuja. Rehecho el 2026-12-26 con la spec aclarada. Lo que depende de la prueba dentro de AC está marcado con **(T-153)** y no se programa antes de la T-154.

## 1. Qué ofrece el juego

| Dato | Dónde está | Qué se sabe |
| --- | --- | --- |
| Si un auto terminó | `ac.getCarState(i, acsys.CS.RaceFinished)` | Otras apps lo leen para cada auto. Sin probar online (T-153). |
| Tiempo restante | `acpmf_graphics`, `sessionTimeLeft`, `float` en ms, offset 152 | Offset calculado a mano (T-153). |
| Total de vueltas | `acpmf_graphics`, `numberOfLaps`, `int`, offset 172 | Igual. Se espera 0 en una carrera por tiempo (T-153). |
| Por tiempo y vuelta extra | `acpmf_static`, `isTimedRace` (596) y `hasExtraLap` (600) | Solo hacen falta para la alternativa de D1. |

La T-152 ya abre las dos memorias, solo para el diagnóstico.

## 2. Protocolo

Se agrega; no se renombra ni se quita nada (C6). Los campos quedan cerrados con la T-154.

| Paquete | Campo | Valor | RF |
| --- | --- | --- | --- |
| `timing`, cabecera | `restante` | ms que faltan, entero de 0 a 86 400 000, o `null` | RF-1, RF-3, RF-4 |
| `timing`, cabecera | `vueltasTotales` | entero mayor o igual a 0, o `null`; 0 es «sin total» | RF-2, RF-3 |
| `timing`, cada auto | `termino` | booleano o `null` | RF-6 a RF-13 |

- **En la app:** `restante` negativo se manda como 0; no finito, de más de 24 h o sin límite (T-153), como `null`. Los dos campos de cabecera son `null` con el tipo sin confirmar. No entran en la firma de la sesión: no disparan un `sesion`.
- **En el backend:** los tres son opcionales y ausente equivale a `null`, también en la cabecera (RNF-5). Un tipo equivocado o fuera de rango invalida el paquete o descarta el auto, como los demás campos.
- **Tamaño:** unos 45 bytes por datagrama y 16 por auto. Se mide con 64 autos (RNF-6).

## 3. Archivos

### App (`AppPython/apps/python/LiveTiming`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `lt/lector.py` | se modifica | Lee los tres datos; cada lectura falla a `null` (RNF-7). | RF-1 a RF-4, RF-7 |
| `LiveTiming.py` | se modifica | Suma los campos de cabecera al `timing`. | RF-1, RF-2 |
| `README.md` | se modifica | Campos nuevos (C6). | — |

### Backend (`ac.livetiming`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `recepcion/PaqueteTiming`, `AutoTiming`, `ParserPaquetes` | se modifican | Campos nuevos y su validación. | RF-1 a RF-3 |
| `salas/Llegada` | nuevo, `record` | Cómo llegó un auto: vueltas, instante y si se vio. Regla nueva RB-26 (C3). | RF-9 a RF-13 |
| `salas/Llegadas` | nuevo | Las llegadas de una sala: registrar, fase, orden y gaps en la meta. RB-26. | RF-6, RF-8, RF-9, RF-11 a RF-13, RF-15, RF-24 |
| `salas/SesionAnterior` | nuevo | La última foto buena y el resultado guardado. Regla nueva RB-27. | RF-16, RF-17, RF-21, RF-22 |
| `salas/Auto` | se modifica | Al llegar, separa lo que se muestra (fijo) de lo que se recibe. Avisa si bajaron sus vueltas. | RF-10, RF-12, RF-15 |
| `salas/DatosCarrera` | se modifica | `cerrar()`: deja fija la parada abierta y quita el incidente. | RF-10, RF-14 |
| `salas/EstadoAuto` | se modifica | Valor nuevo `LLEGO`. | RF-7, RF-12, RF-14 |
| `salas/Clasificador` | se modifica | Con llegadas, usa el orden de `Llegadas`, suma las filas de los que dejaron su lugar y oculta al que lo ocupa. | RF-9, RF-12 |
| `salas/CalculadorGaps` | se modifica | Con llegadas, el gap y el intervalo de los que llegaron se miden en la meta. | RF-11, RF-13 |
| `salas/Largada` | se modifica | `esNuevaLargada`, de toda la sala. | RF-15, RF-16 |
| `salas/Sala` | se modifica | Guarda `restante` y `vueltasTotales` (RB-25), engancha lo anterior y completa la foto. | RF-1 a RF-5, RF-15, RF-16, RF-25 |
| `salas/RegistroSalas`, `ProcesadorPaquetes` | se modifican | Entregan los resultados anteriores al publicador en cada `Tick`. | RF-18, RF-23 |
| `publicacion/EstadoSala`, `AutoEstado`, `PublicadorEstado` | se modifican | Contrato nuevo y la copia que lee REST. | RF-1 a RF-8, RF-18, RF-23, RF-24 |
| `publicacion/ResultadoSesion` | nuevo, `record` | Foto inmutable de la sesión anterior (C5, C8). RB-27. | RF-18 a RF-20, RF-24 |
| `publicacion/ControladorEstado` | se modifica | `GET /api/salas/{código}/anterior`. | RF-18, RF-23, RF-26 |

### Frontend (`frontend/src/app`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `estado-sala.ts` | se modifica | Tipos del contrato nuevo, con `ResultadoSesion`. | todos |
| `formatos.ts`, `textos.ts` | se modifican | `formatearRestante`, `textoDeAvance` y los textos (RNF-3). | RF-1 a RF-4, RF-6, RF-8, RF-20, RF-24 |
| `pantalla-sala.{html,ts,css}` | se modifican | Cabecera, «Llegó», botón y vista de la sesión anterior. | RF-1 a RF-8, RF-12, RF-18, RF-24, RF-27 |
| `resultado-anterior.{ts,html,css}` | nuevo | Pide `/anterior` y dibuja la tabla fija. | RF-18 a RF-20, RF-24, RF-26, RF-27 |
| `eventos.ts`, `servicio-seguimiento.ts` | se modifican | Sin cambios de posición desde la bandera. | RF-14 |
| `tendencia.ts` | se modifica | Una medición con alguien que llegó no es válida. | RF-14 |

`barra-pista` y `seguimiento.ts` no cambian: la barra solo dibuja `en_pista`, y la fila del que llegó conserva `i` y nombre, así que se lo sigue siguiendo (RF-12).

### Pruebas

| Archivo | Cambio |
| --- | --- |
| `AppPython/tests/fake_ac/ac.py`, `acsys.py`, `correr_app.py` | Opciones `--vueltas N` y `--duracion S`: terminan la carrera, con vuelta de enfriamiento, un doblado, un auto que se va después de llegar y otro que queda en boxes sin llegar. |
| `AppPython/tests/test_fin_sesion.py` | nuevo: conversiones y campos de la cabecera. |
| `backend/src/test/resources/datagramas/` | Datagramas nuevos; los viejos se conservan para RNF-5. |

## 4. Modelo de datos

**`Llegada`:** `vueltas`, `vista`, `epoca`, `instante` (`ts`), `cruceExacto` y `posJuego` (`posVivo` de ese `timing`; null sin dato).

- `epoca` cuenta los reemplazos de emisor. Dos `instante` solo dan un gap dentro de la misma; para ordenar, la época menor va antes.
- `instante` es el cruce de la meta interpolado que ya calcula RB-14. Si falta, es el `ts` del `timing`: sirve para ordenar pero no para un gap (`cruceExacto` falso).

**`Llegadas`** (una por sala): por cada lugar `i`, el `Auto` y su `Llegada`; las vueltas de cada auto sin llegar al caer la bandera; `epoca`; y si la app informa las llegadas (llegó algún `termino` no nulo).

**`Auto`** suma `fijo` (`AutoTiming` con las vueltas, la última y la mejor de la llegada; null si no llegó) y `bajaron` (sus vueltas bajaron, confirmado como en RB-13). `mostrado()` devuelve `fijo` o el último `timing`. El último `timing` se sigue guardando después de llegar: hace falta para reconocer la nueva largada.

**`SesionAnterior`** (una por sala): `actual` (última foto buena), `bajaDesde`, `guardada` y `numero`.

**Foto.** Todo lo nuevo es `null` o neutro cuando no corresponde:

| Dónde | Campo | Valor |
| --- | --- | --- |
| `EstadoSala` | `restanteMs` | `null` en una carrera cuyo total no sea 0, o con el tipo sin confirmar |
| `EstadoSala` | `vueltasTotales` | solo en carrera y mayor que 0; si no, `null` |
| `EstadoSala` | `fase` | `en_curso`, `bandera` o `terminada`; `null` fuera de carrera |
| `EstadoSala` | `ordenSegunJuego` | si hay alguna llegada no vista |
| `EstadoSala` | `anterior` | número del resultado guardado; 0 si no hay |
| `AutoEstado` | `estado` | valor nuevo `llego`; esa fila va con `viejo` e `incidente` en false y `spline` en `null` |

**`ResultadoSesion`:** `numero`, `pista`, `layout`, `tipo`, `cierre` (`terminada`, `sin_terminar`, `sin_datos`; `null` si no fue carrera), `ordenSegunJuego` y `autos` con `posicion`, `piloto`, `auto`, `vueltas`, `mejor`, `gapLider`, `vueltasDoblado` y `desenlace` (`llego`, `en_carrera`, `abandono`; `null` si no fue carrera o el cierre es `sin_datos`).

## 5. Funciones y algoritmo

El tiempo de las llegadas es el `ts` de la app. El tope de 10 s usa el `ahora` que recibe cada función, del `Clock` (C11).

### Llegadas (RB-26)

```
aplicarTiming(auto, datos, ts):                          # solo en carrera
  si el auto no llegó:
      aplicar como siempre                               # RB-13, RB-14, RB-24
      si termino = true y vueltas > 0: llegar(auto, datos, ts)
      recordar si termino = false                        # para saber si la llegada fue vista
  si ya llegó:
      guardar datos como último timing, sin tocar cruces ni datos de carrera
      ts - llegada.ts <= 2000: tomar última y mejor en «fijo» y darle al historial
                               la última, con las vueltas de la llegada      # RF-10
      después: una sola vez, cerrar en el historial la vuelta pendiente sin tiempo

llegar(auto, datos, ts):
  exacto   = cruces[0] existe y es de la vuelta «vueltas»
  instante = exacto ? cruces[0].instante : ts
  registrar Llegada(vueltas, vista, epoca, instante, exacto, posVivo)
  auto.fijo = datos; auto.carrera.cerrar()
  si es la primera: anotar vueltasEnBandera de cada auto sin llegar

vueltasEnBandera(auto):
  si cruzó la meta en su vuelta actual en o después del instante de la primera llegada
      -> vueltas - 1                                     # ya la cruzó: está por llegar
  si no -> vueltas
  # a quien aparece después de la bandera se le anotan las de su primer dato

fase(filas):                                             # RF-6, RF-8
  sin llegadas                                        -> en_curso
  alguien sin llegar, conectado y con boxes != true   -> bandera
  si no                                               -> terminada

ordenar(autos, fase):                                    # RF-9, RF-12, RF-13
  grupo:   llegó 0
           conectado sin llegar: 0 con bandera, 1 si terminada
           desconectado sin llegar: 2
  grupos 0 y 1, por:
    1. vueltas, descendente: las de la llegada, o max(vueltas, vueltasEnBandera + 1)
    2. no vista, vista, sin llegar
    3. vistas: epoca, instante, posJuego · no vistas: posJuego · sin llegar: posVivo
    4. i
  grupo 2: el criterio de RB-12
  (un dato null va siempre al final)

gapEnLaMeta(a, b):                                       # RF-11; a llegó
  b no llegó                                      -> sin dato
  a.vueltas < b.vueltas                           -> +N vueltas (solo contra el ganador)
  a.vueltas > b.vueltas                           -> sin dato
  misma época, las dos vistas y con cruce exacto  -> a.instante - b.instante
  si no                                           -> sin dato
ganador = la primera fila que llegó
los que no llegaron: el cálculo de RB-14; los cruces de quien llegó ya no cambian
```

Si en un `sesion` aparece otro piloto en el lugar de uno que llegó, `Llegadas` se queda con el `Auto` viejo y el plantel recibe uno nuevo, que no se muestra. Las vueltas para REST salen de los autos que se muestran, así las del que se fue siguen disponibles.

### Nueva largada (RF-15, RF-16)

```
esNuevaLargada(autos):                                   # en cada Tick, en carrera, antes de la foto
  presentes = conectados con piloto que alguna vez tuvieron vueltas > 0
  si presentes está vacío: no                            # quien nunca largó no «vuelve» a la grilla
  sí, si todos los presentes tienen «bajaron»            # también al volver a la grilla: ahí les bajan
  # «bajaron» se marca con la baja confirmada (RB-13) y se quita al completar otra vuelta o cambiar de piloto
si es: sesionAnterior.archivar(); llegadas.borrar(); cada auto empieza de cero
```

El borrado de datos de carrera que la rama 14 hace al volver a la grilla sin vueltas previas sigue igual.

### Sesión anterior (RB-27)

```
enCadaTick(foto, ahora):                                 # RF-21
  baja = algún piloto de «actual» (mismo i y nombre) tiene ahora menos vueltas,
         o tenía mejor vuelta y ahora no
  si no hay baja:               bajaDesde = null; actual = foto
  si bajaDesde es null:         bajaDesde = ahora        # se conserva «actual»
  si ahora - bajaDesde >= 10 s: bajaDesde = null; actual = foto

archivar():                                              # antes de borrar el plantel
  si «actual» tiene alguna fila con vueltas > 0:         # RF-16, RF-17
      numero++; guardada = resultado(actual, numero)
  actual = null; bajaDesde = null

resultado(foto, numero):                                 # RF-19, RF-20; pura
  cierre = no es carrera -> null · la app no informa llegadas -> sin_datos
           fase terminada -> terminada · si no -> sin_terminar
  desenlace = llego -> llego · en_pista -> en_carrera
           boxes con fase en_curso -> en_carrera · si no -> abandono
```

Se archiva en el reinicio de sala (RB-10) y en la nueva largada. Un tipo no soportado no archiva: la sala conserva su foto. Al borrarse la sala se va todo (RF-22).

### Cabecera

`Sala` guarda `restante` y `vueltasTotales` de cada `timing` cuyo `ts` no sea menor que el último aplicado, y los borra en un reinicio (RB-25). Sin paquetes no cambian, así que quedan quietos con la sala sin datos o finalizada (RF-5).

Frontend, puras: `formatearRestante(ms)` (`m:ss`, `h:mm:ss` desde una hora, segundos hacia arriba, `0:00` en 0) y `textoDeAvance(sala)`: bandera o final si los hay; si no, `min(vueltas del líder + 1, total)`; si no, el tiempo; si no, vacío.

## 6. Interfaz

- **Cabecera**, después del tipo: `23:41`, `Vuelta 12 de 20`, `🏁 Bandera a cuadros · llegaron 5 de 18` o `🏁 Carrera terminada`. Los que llegaron son las filas `llego`; el total suma las `en_pista`. Con `ordenSegunJuego`, al lado, «orden de llegada según el juego».
- **Tabla:** `🏁 Llegó` en Estado, sin atenuar ni marcar como dato viejo. Conserva `↑N` y `↓N` (RF-25).
- **Sesión anterior:** el botón está junto a «Eventos» mientras `anterior` > 0. Al tocarlo se cierran el panel y el feed, y en el lugar de la barra, la tabla y la descarga aparece `Sesión anterior: Qualy · Monza · layout`, la aclaración que corresponda («sin terminar», «sin datos de llegada», «orden de llegada según el juego»), la tabla y «Volver a la sesión actual». La última columna solo se ve si fue una carrera con datos de llegada.
- **Mientras se mira:** si cambia `anterior` se vuelve a pedir; con la conexión cortada se conserva; con la sala inactiva o llena se cierra (RF-27). Un pedido que falla o tarda más de 10 s muestra «no se pudo cargar», «Reintentar» y «Volver» (RF-26).
- **Celular:** la tabla anterior usa las mismas reglas de ancho que la actual (RNF-2).

## 7. REST

`GET /api/salas/{código}/anterior` responde el `ResultadoSesion`; 404 si la sala existe y no tiene resultado; y `inactiva`, 400 y 429 como `/estado`. Tiene su propio límite de 60 pedidos por minuto por IP. En cada `Tick` se publican los resultados antes que las fotos, para que la página nunca vea un número que todavía no se puede pedir.

## 8. Decisiones

| # | Decisión | Por qué | Alternativa descartada | RF |
| --- | --- | --- | --- | --- |
| D1 | Detectar la llegada con `RaceFinished` **(T-153)**. | Lo decide el juego: sirve igual por vueltas, por tiempo y con vuelta extra. | **Queda de reserva si solo anda para el auto propio:** la bandera cae cuando un auto alcanza `vueltasTotales` o, por tiempo, cuando el líder cruza la meta con `restante` en 0 (una vuelta más si hay vuelta extra); después llega cada auto que suma una vuelta. Cambia cuándo se llama a `llegar` y suma `vueltaExtra` al protocolo. | RF-6, RF-7 |
| D2 | Mandar los datos en `timing`. | El tiempo se ve correr sin que la página lo adivine. | En `sesion`, cada 5 s: habría que interpolar. | RF-1, RF-5 |
| D3 | Ordenar por la llegada que vio la sala. | La posición del juego puede cambiar en la vuelta de enfriamiento o en boxes. | Congelar `posVivo`: un doblado quedaría mal ubicado. | RF-9 |
| D4 | Contar para los que siguen corriendo las vueltas al caer la bandera, más una. | Entre cruzar la meta y recibir `termino` pueden pasar 2 s: con `vueltas + 1` el segundo aparecería un momento delante del ganador. | `vueltas + 1` en vivo. | RF-9 |
| D5 | `llego` es un valor más de `estado`. | La barra, el feed, los vecinos y el atenuado ya miran `estado`: quedan bien sin casos nuevos. | Un booleano aparte, que cada uno tendría que consultar. | RF-7, RF-12, RF-14 |
| D6 | Fijar lo que se muestra y seguir guardando lo que llega. | Sin los datos crudos, los que llegaron nunca «vuelven a la grilla» y no se reconocería la carrera siguiente. | Ignorar los `timing` del que llegó. | RF-10, RF-15 |
| D7 | La nueva largada exige a alguien conectado que haya tenido vueltas. | Si al final solo queda en boxes uno que nunca largó, parecería una grilla y se borraría el resultado. | Usar la regla de la rama 14 tal cual. | RF-15, RF-16 |
| D8 | Guardar en cada `Tick` la foto, que ya es inmutable, y convertirla al archivar. | Cuando llega el aviso, los datos pueden estar borrados. No cuesta una copia más. Puede perder lo de los últimos 250 ms; se acepta. | Copiar la tabla en el reinicio. | RF-21 |
| D9 | Sesión anterior por REST, con un número en la foto. | Hasta 64 filas que no cambian no viajan dos veces por segundo. | Dentro de `EstadoSala`. | RF-18 |
| D10 | `/anterior` con su propio límite. | Igual que `/vueltas`: no deja sin pedidos a la tabla. | Compartir el límite. | RF-18 |
| D11 | Una sola sesión anterior. | Alcanza para ver la qualy durante la carrera y acota la memoria. | Una lista. | RF-16 |

## 9. Tests

Los plazos se prueban con su valor exacto (C9) y con `RelojFalso` (C11).

| Test | Qué prueba | RF |
| --- | --- | --- |
| App: `test_fin_sesion.py` | Conversiones, tipo sin confirmar, funciones ausentes | RF-1 a RF-4 |
| `ParserPaquetesTest` y datagramas | Campos ausentes, `null`, de otro tipo y fuera de rango; los datagramas viejos dan lo mismo | RF-3, RNF-5 |
| `LlegadasTest` (nuevo) | Orden: mismas vueltas, doblado que cruza antes que el segundo, segundo que cruzó y todavía no llegó, empate de instante, no vista, otra época, terminada con uno en boxes. Gaps. Fase, también si alguien vuelve a pista | RF-6, RF-8, RF-9, RF-11, RF-13, RF-24 |
| `LlegadaEnSalaTest` (nuevo) | Última vuelta a los 2000 y 2001 ms, enfriamiento, boxes, desconexión, otro piloto en el lugar, fuera del plantel, señal que se retira, ganadas y perdidas, reinicio | RF-7, RF-10, RF-12, RF-14, RF-15, RF-25 |
| `LargadaTest` | Todos en grilla, todos con bajas, un solo auto con baja, solo queda quien nunca largó | RF-15, RF-16 |
| `SesionAnteriorTest` (nuevo) | Cambio de tipo, nueva largada, sin vueltas, borrado de vueltas y de tiempos a los 9999 y 10 000 ms, tipo no soportado, los cierres y finales | RF-16, RF-17, RF-19 a RF-22 |
| `FotoTest` | `restanteMs`, `vueltasTotales` y `fase` por tipo; quietos sin datos; `null` tras un reinicio | RF-1 a RF-6 |
| `ControladorEstadoTest`, `EstadoSalaTest` | `/anterior` con 200, 404, 400, 429 e inactiva; la clave no aparece | RF-18, RF-23, RF-26, C8 |
| `formatos.spec.ts`, `cabecera.spec.ts`, `tabla.spec.ts` | `0:00`, `23:41`, `1:02:05`, tope del total, textos de la bandera, fila que llegó y se fue | RF-1 a RF-8, RF-12, RF-24, RF-25 |
| `barra-pista.spec.ts`, `tendencia.spec.ts`, `eventos.spec.ts`, `servicio-seguimiento.spec.ts` | Los que llegaron no salen en la barra, no dan tendencia ni eventos; sin cambios de posición desde la bandera; el seguimiento se conserva | RF-12, RF-14 |
| `resultado-anterior.spec.ts` (nuevo), `pantalla-sala.spec.ts` | Botón, tabla, aclaraciones, error y reintento, segundo cambio, corte, sala inactiva y llena | RF-18 a RF-20, RF-24, RF-26, RF-27 |

Comandos:

- App, desde `AppPython/`: `python -m unittest discover -s tests` y `python tests/check_py33.py`; además `listener.py` con `correr_app.py --autos 64` (RNF-6).
- Backend, desde `backend/`: `./mvnw -B clean test`.
- Frontend, desde `frontend/`: `npx ng test --watch=false`.
- A mano: Chrome a 360, 600, 1000 y 1280 px con el simulador (RNF-1, RNF-2) y una carrera completa dentro de AC. RNF-4 se comprueba con `git diff` de `pom.xml` y `package.json`.

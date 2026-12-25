# Plan: Datos de carrera

**Rama:** `feature/datos-carrera`  
**Ver también:** [Spec](spec.md) · [Tareas](tasks.md) · [Constitución](../../constitucion.md) · [Plan maestro](../../plan.md)

Los datos se calculan en el backend, para que sean iguales para todos y sobrevivan a una recarga (RF-20). La página solo los dibuja. No cambian la app del juego, el protocolo ni las dependencias (RNF-4).

## 1. Archivos

### Backend (`ac.livetiming`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `salas/DatosCarrera.java` | nuevo | Datos de un auto: referencia, paradas, velocidad máxima e incidente. Uno por `Auto`, como `HistorialVueltas`. Regla nueva RB-24 (C3). | RF-4 a RF-14 |
| `salas/Largada.java` | nuevo | `enum` `DESCONOCIDA`, `EN_GRILLA`, `VISTA`, `NO_VISTA` y la función pura que decide el paso siguiente. | RF-3, RF-9 |
| `salas/Auto.java` | se modifica | Le pasa cada `timing` a `DatosCarrera`; lo borra al cambiar de piloto o al confirmarse una baja de vueltas; lo avisa al reemplazar el emisor. | RF-21, RF-22 |
| `salas/Sala.java` | se modifica | Guarda el estado de la largada, lo avanza en cada `Tick` y suma los campos a la foto. | RF-1 a RF-3, RF-19 |
| `salas/RegistroSalas.java` | se modifica | Avanza la carrera de cada sala justo antes de armar las fotos, en el `Tick`. | RF-3 |
| `publicacion/AutoEstado.java`, `EstadoSala.java` | se modifican | Contrato nuevo. | todos |

El reinicio de sala ya borra el plantel; `Sala` además vuelve la largada a `DESCONOCIDA` (RF-21).

### Frontend (`frontend/src/app`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `estado-sala.ts` | se modifica | Tipos del contrato nuevo. | todos |
| `formatos.ts`, `textos.ts` | se modifican | `↑N` y `↓N`, km/h y textos nuevos (RNF-3). | RF-1, RF-10 |
| `pantalla-sala.{html,ts,css}` | se modifican | Flecha junto a la posición, incidente en la columna Estado y la barra arriba de la tabla. | RF-1, RF-2, RF-12, RF-15, RF-19 |
| `panel-piloto.{html,ts,css}` | se modifica | Bloque de datos de carrera y velocidad máxima, con sus aclaraciones. | RF-3, RF-4, RF-6, RF-7, RF-9 a RF-11 |
| `barra-pista.{ts,html,css}` | nuevo | La línea de la vuelta con los autos. | RF-15 a RF-18 |

### Pruebas

| Archivo | Cambio | Responsabilidad |
| --- | --- | --- |
| `AppPython/tests/correr_app.py`, `tests/fake_ac/ac.py` | se modifican | Opción `--largada`: grilla detenida unos segundos, una parada con detención y un auto que queda parado en la pista. Es el simulador, no la app del juego. |

## 2. Modelo de datos

**`DatosCarrera`** (mutable, solo el hilo escritor, C5):

| Campo | Notas |
| --- | --- |
| `referencia` | posición de referencia; null sin fijar |
| `paradas` | cantidad |
| `enParada` | si hay una parada abierta |
| `inicioParada` | `ts`; null si ya no se puede medir |
| `duracionParada` | ms de la última; null sin dato |
| `vueltasAlSalir` | `vueltas` al volver a la pista; null sin dato |
| `enBoxes`, `conectado` | último valor con dato, para ver el paso de pista a boxes |
| `velocidadMaxima` | km/h; null sin dato |
| `lentoDesde`, `ultimoTs` | `ts`; para los 3 s del incidente |
| `incidente` | marca actual |

**Foto.** `AutoEstado` suma `cambioPosicion` (referencia menos posición), `paradas`, `boxesMs`, `vueltasDesdeParada`, `velocidadMaxima` (entero), `incidente` y `spline`. `EstadoSala` suma `largadaVista` (boolean: verdadero en `EN_GRILLA` y `VISTA`).

Fuera de carrera, `cambioPosicion`, `paradas`, `boxesMs` y `vueltasDesdeParada` van en null e `incidente` en false (RF-19). `cambioPosicion` es null además para un desconectado (RF-2).

## 3. Funciones puras y algoritmo

El «hoy» de estas funciones es el `ts` de la app, como en los gaps: no usan reloj (C11).

```
pasoDeLargada(estado, autos conectados y con nombre):        # en cada Tick, solo en carrera
  alguienCorre  = alguno con vel > 30
  todosEnGrilla = hay autos, todos con timing, vueltas = 0 y vel < 5
  si todosEnGrilla                                  -> EN_GRILLA   # también al volver a largar
  si estado = EN_GRILLA y alguienCorre              -> VISTA
  si estado = DESCONOCIDA y (alguienCorre o alguno con vueltas > 0) -> NO_VISTA
  si no -> estado

al pasar de VISTA o NO_VISTA a EN_GRILLA: borrar los DatosCarrera de todos (RF-22)

despuésDeClasificar(filas):                                  # referencia (RF-1, RF-3)
  si EN_GRILLA: referencia = posición de cada fila           # queda la última antes de largar
  si VISTA o NO_VISTA: fijar la referencia solo a quien no tenga

aplicar(timing, ts, largada):                                # RF-4 a RF-14
  si conectado y vel no es null: velocidadMaxima = max(...)
  largada = largada en {VISTA, NO_VISTA}

  si el auto está desconectado:
      si enParada: cerrar sin duración (RF-8)
      incidente = false; lentoDesde = null
  si no:
      si enParada y ts - ultimoTs >= 3000: inicioParada = null            # RF-8
      si largada y enBoxes = false y boxes = true y antes estaba conectado:
          paradas++; enParada = true; inicioParada = ts; duracionParada = null
      si enParada e inicioParada no es null: duracionParada = ts - inicioParada   # RF-6
      si enParada y boxes = false: enParada = false; vueltasAlSalir = vueltas

      si boxes = true o vel >= 30 o no largada: incidente = false; lentoDesde = null
      si no, si vel es null o boxes es null: lentoDesde = null            # RF-14
      si no:
          si lentoDesde es null o ts - ultimoTs > 1500: lentoDesde = ts
          si ts - lentoDesde >= 3000: incidente = true
  guardar enBoxes (si boxes no es null), conectado y ultimoTs

vueltasDesdeParada = null si no hay parada, si está abierta o si falta un dato;
                     si no, vueltas - vueltasAlSalir

emisorReemplazado(): inicioParada = null; si enParada: duracionParada = null; lentoDesde = null; ultimoTs = null
```

`vueltas`, `vel` y la posición en la grilla se toman como vienen. Que AC mande en la grilla 0 vueltas, velocidad 0 y la posición de largada es un **supuesto sin probar** (T-151).

Frontend, puras: `formatearCambio(n)` (`↑2`, `↓1`, vacío con 0 o null).

## 4. Interfaz

- **Posición:** `3` y al lado `↑2`, en verde oscuro, o `↓1`, en rojo oscuro (4,5:1). El sentido lo da la flecha, no el color. En el celular va debajo del número.
- **Incidente:** en la columna Estado, `⚠ posible incidente` en lugar de «En pista».
- **Panel:** arriba de las vueltas, en carrera «Paradas», «Última en boxes» y «Vueltas desde la última»; siempre «Velocidad máxima». Sin largada vista, una nota: «ganadas y paradas contadas desde que la sala recibe la carrera».
- **Barra:** una línea horizontal de borde a borde, la meta a la izquierda. Cada auto es un botón redondo con su posición, en `left: spline%`. El seguido va más grande, con borde y `z-index` mayor. Solo en carrera; atenuada junto con la tabla sin conexión.

## 5. Decisiones

| # | Decisión | Por qué | Alternativa descartada | RF |
| --- | --- | --- | --- | --- |
| D1 | Calcular en el backend. | Iguales para todos y sobreviven a la recarga. | En la página, como el feed: cada uno vería números distintos. | RF-20 |
| D2 | Medir tiempos con el `ts` de la app. | No suma la demora de la red y es determinista en los tests. | El reloj del backend: un atraso de paquetes alargaría la parada. | RF-4, RF-12 |
| D3 | Decidir la largada en el `Tick`, con todo el plantel. | El `timing` llega partido en varios datagramas. | Decidir en cada datagrama: vería media grilla. | RF-3 |
| D4 | Mandar `spline` en la foto. | La barra no necesita nada más. | Un endpoint aparte: más pedidos para un número por auto. | RF-15 |
| D5 | Animar la barra con una transición CSS. | Con 2 datos por segundo se ve continua, sin código. | Interpolar en TypeScript: es de la rama 17. Al cruzar la meta no se anima. | RF-15 |

## 6. Tests

- Backend (`cd backend && ./mvnw -B clean test`): `DatosCarreraTest` (paradas, velocidad e incidente, con los bordes 29 y 30 km/h y 2999 y 3000 ms), `LargadaTest` y `DatosCarreraEnSalaTest` (referencia, foto, práctica, reinicio, cambio de piloto y nueva largada).
- Frontend (`cd frontend && npx ng test --watch=false`): `formatos.spec.ts`, `tabla.spec.ts`, `panel-piloto.spec.ts` y `barra-pista.spec.ts`.
- A mano: Chrome de 360 a 1280 px con el simulador (RNF-1, RNF-2) y una largada dentro de AC.

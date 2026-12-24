# Plan 12 — Vueltas y ritmo

**Rama:** `feature/vueltas-y-ritmo`  
**Spec:** [spec.md](spec.md) (aprobada)  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md)

## 1. Resumen

El backend ya guarda las vueltas. Falta anotar el paso por boxes, calcular el ritmo, publicarlo en la tabla y entregar las vueltas por una ruta REST nueva. El frontend suma la columna, el panel con el gráfico y la descarga. No cambian la app de Python ni el protocolo UDP, y no se suman dependencias (RNF-6, C1, C6).

```
timing → HistorialVueltas (vuelta + boxes) → Ritmo (mediana, cuenta, promedio)
  → EstadoSala: ritmo y versionVueltas por auto, reinicios      (REST y STOMP, como hoy)
  → VueltasSala: GET /api/salas/{código}/vueltas                 (panel y descarga)
```

## 2. Backend: archivos y responsabilidades

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `salas/Vuelta` | cambia | Suma `boxes`. | RF-7 |
| `salas/HistorialVueltas` | cambia | Acumula el paso por boxes, lleva la `version` y guarda el `Ritmo` calculado hasta el próximo cambio. | RF-3 |
| `salas/Ritmo` | nuevo | Función pura: mediana, qué vueltas cuentan y promedio. | RF-1 a RF-3 |
| `salas/Auto` | cambia | Le pasa `boxes` al historial. | RF-7 |
| `salas/Sala` | cambia | Pone `ritmo` y `versionVueltas` en la foto, cuenta los `reinicios` y arma `VueltasSala`. | RF-1, RF-10, RF-19 |
| `salas/RegistroSalas`, `salas/ProcesadorPaquetes` | cambian | En cada `Tick` arman las vueltas de cada sala y las entregan al publicador. | RF-8 |
| `publicacion/AutoEstado`, `publicacion/EstadoSala` | cambian | Campos nuevos. | RF-1, RF-10 |
| `publicacion/VueltasSala` | nuevo | Records inmutables de la respuesta. | RF-19, RF-21 |
| `publicacion/PublicadorEstado` | cambia | Guarda el mapa de vueltas que lee REST, igual que el de fotos. | RF-27 |
| `publicacion/ControladorEstado` | cambia | Ruta `/vueltas`, con su propio límite de pedidos. | RF-19, RF-27, RNF-3 |

### Contrato nuevo

`EstadoSala` suma `reinicios` (cuántas veces se borró el plantel). Cada auto suma `ritmo` (ms o `null`) y `versionVueltas` (sube con cada cambio de su historial).

`GET /api/salas/{código}/vueltas`:

```json
{"codigo":"…","pista":"…","layout":"…","tipo":2,
 "autos":[{"i":0,"piloto":"…","auto":"…","version":7,"mediana":91234,
   "vueltas":[{"numero":1,"tiempo":93500,"boxes":false,"cuenta":true}]}]}
```

- Sin sala: `{"estado":"inactiva"}`. Código inválido: 400. Límite: 429.
- Entran los autos con historial y nombre; si el actual está vacío, el último que tuvo (RF-19).
- No lleva la clave ni la IP (RNF-4, C8).

### Funciones puras (backend)

Ninguna depende de la hora: el ritmo sale solo del historial, así que no reciben «hoy».

- `Ritmo.calcular(vueltas) → (mediana, cuenta[], promedio)`

### Algoritmos

**Paso por boxes** (en `HistorialVueltas`):

```
enBoxes = false                      // lo visto en la vuelta que se recorre
en cada timing aplicado (después de la regla de bajas; el ignorado no cuenta):
    si vueltas sube:
        la vuelta que se abre toma enBoxes; las salteadas van con boxes = false
        enBoxes = (boxes == true)    // este timing ya es de la vuelta siguiente
    si no:
        enBoxes = enBoxes o (boxes == true)
reiniciar() → enBoxes = false, version++
agregar()   → version++
```

Con la vuelta pendiente de su tiempo, `boxes` queda fijado al abrirla. Si el pit lane cruza la línea, quedan marcadas la de entrada y la de salida.

**Ritmo:**

```
base = tiempos de las vueltas con tiempo y sin boxes, ordenados
si base está vacía → mediana = null, nada cuenta, promedio = null
dobleMediana = base[(n-1)/2] + base[n/2]                       // entero, sin decimales
cuenta(v) = v.tiempo != null y no v.boxes y v.tiempo * 200 <= dobleMediana * 107
promedio = redondeo(media de los últimos 5 tiempos que cuentan)
mediana publicada = redondeo(dobleMediana / 2)
```

## 3. Frontend: archivos y responsabilidades

| Archivo (`frontend/src/app/`) | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `estado-sala.ts`, `vueltas-sala.ts` | cambia, nuevo | Tipos del contrato. | RF-1, RF-19 |
| `servicio-vueltas.ts` | nuevo | Pide `/vueltas`, reintenta y conserva lo último. | RF-8, RF-11, RF-26 |
| `panel-piloto.ts` y `.html`/`.css` | nuevo | Datos del piloto, mediana, lista, selector de comparación y gráfico. | RF-4, RF-6, RF-7, RF-9, RF-13, RF-18 |
| `grafico-ritmo.ts` | nuevo | SVG con las dos series y el punto más cercano. | RF-12, RF-14 a RF-17 |
| `grafico.ts` | nuevo | Funciones puras del gráfico. | RF-12, RF-15, RF-17 |
| `exportar.ts` | nuevo | Funciones puras que arman CSV, JSON y nombre. | RF-21 a RF-25 |
| `descarga.ts` | nuevo | Botones CSV y JSON, aviso, error y reintento. | RF-19, RF-20, RF-26 |
| `pantalla-sala.*` | cambia | Columna «Ritmo», fila que abre el panel, disposición y cierre. | RF-1, RF-2, RF-4, RF-5, RF-6, RF-10 |
| `textos.ts` | cambia | Textos nuevos, incluidos los títulos del CSV. | RNF-5 |

### Funciones puras (frontend)

- `armarSeries(autoA, autoB?) → tramos y puntos en coordenadas 0..1` (corta donde falta un número de vuelta).
- `puntoMasCercano(puntos, x, y, ancho, alto) → punto | null`
- `armarCsv(sala, hoy: Date) → texto` · `armarJson(sala, hoy: Date) → texto` · `nombreArchivo(sala, hoy: Date, extension) → texto`
- `celda(texto) → texto` (escapa y neutraliza fórmulas)

### Algoritmos

**Cuándo pedir las vueltas** (panel abierto):

```
pedir al abrir
pedir cuando cambia versionVueltas del piloto abierto o del comparado
si falla: conservar lo mostrado y reintentar a los 3 s (10 s después de un minuto)
si hay un pedido en curso y vuelve a cambiar la versión: pedir otra vez al terminar
```

**Cuándo cerrar** (con cada foto):

```
cerrar si: la sala está inactiva o llena, cambió `reinicios`,
           o la fila abierta desapareció o cambió de piloto
quitar la comparación si: la fila comparada desapareció o cambió de piloto,
           o su historial quedó vacío después de tener vueltas
```

**CSV:**

```
BOM UTF-8, separador ';', fin de línea CRLF
Pista;…  /  Layout;…  /  Tipo;…  /  Descarga;AAAA-MM-DDThh:mm:ss±hh:mm  /  línea vacía
Piloto;Auto;Vuelta;Tiempo (ms);Boxes;Cuenta
filas por piloto (y por i si se repite el nombre) y número de vuelta
celda: si, sin espacios delante, empieza con = + - @ → anteponer un tabulador y entrecomillar
       si tiene ; " \r \n → entrecomillar y duplicar las comillas
```

Nombre: `vueltas_<pista>_<tipo>_<AAAA-MM-DD_hhmm>.<csv|json>`, sin caracteres inválidos en Windows; pista sin dato → `sala`.

## 4. Cómo se ve

- **Tabla:** «Ritmo» va después de «Mejor». En menos de 600 px entra en la segunda línea.
- **Fila:** el nombre del piloto es un botón y toda la fila responde al toque. La fila abierta queda resaltada.
- **Panel:** desde 1000 px, columna de 22rem a la derecha; por debajo, fijo a pantalla completa con botón «Cerrar».
- **Contenido del panel:** nombre y auto, «Mediana», gráfico, selector «Comparar con», lista de vueltas (marca «B» de boxes; las que no cuentan, en gris y con «no cuenta»).
- **Gráfico:** línea continua y puntos redondos para el piloto abierto; línea de trazos y puntos cuadrados para el comparado, con sus nombres debajo (RF-14). Menor y mayor tiempo en el eje vertical, primera y última vuelta en el horizontal.
- **Descarga:** bajo la tabla, «Descargar CSV», «Descargar JSON» y «Las vueltas se borran al cambiar de sesión».

## 5. Decisiones

| # | Decisión | Por qué | Alternativa descartada | RF |
| --- | --- | --- | --- | --- |
| D23 | **Las vueltas van por una ruta REST aparte,** no en `EstadoSala`. | La foto sale 4 veces por segundo; con 200 vueltas por auto pesaría cientos de KB. | Mandarlas por STOMP: tráfico que casi nadie mira. | RF-8, RF-19 |
| D24 | **El panel pide cuando cambia `versionVueltas`.** | Unos 2 pedidos por minuto y la vuelta se ve enseguida. | Consultar cada tanto: o es lento o gasta el cupo. | RNF-1, RNF-3 |
| D25 | **`/vueltas` tiene su propio límite** de 60 por minuto por IP. | El panel no puede dejar sin cupo a la tabla. | Compartir el de `/estado`. | RNF-3 |
| D26 | **El hilo escritor arma una copia inmutable** y REST solo la lee; cada auto la rehace solo si cambió su historial. | Cumple C5 y D5 sin trabajo de más en cada `Tick`. | Pedirle las vueltas al escritor por la cola: REST esperaría al hilo. | RF-27 |
| D27 | **El ritmo y «cuenta» los calcula el backend.** | Un solo lugar para la regla, y la tabla y el archivo coinciden. | Calcularlo en el navegador: obliga a bajar todas las vueltas. | RF-1 a RF-3 |
| D28 | **La descarga se arma en el navegador.** | La fecha y la zona son las del navegador (RF-21) y el backend queda con una sola ruta. | Generar el CSV en el backend. | RF-19 a RF-25 |
| D29 | **Gráfico en SVG propio.** | Sin dependencias (C1). | Una librería de gráficos. | RF-12 a RF-17 |
| D30 | **Tabulador para neutralizar fórmulas** en el CSV. | La celda se ve igual. | Apóstrofo: queda visible al abrir un CSV. | RF-24 |
| D31 | **La tabla se adapta al ancho de su contenedor,** no al de la ventana. | Con el panel abierto a 1000 px le quedan unos 640. | Ocultar columnas con el panel abierto. | RF-5, RNF-2 |

## 6. Cambios a los documentos

- **Spec general:** filas nuevas en «Reglas del backend» (RB-22 Ritmo, RB-23 Vueltas hacia el navegador, con su límite), campos nuevos en «Contrato hacia el navegador» y la pantalla (C3).
- **Plan maestro:** filas de `panel-piloto`, `grafico-ritmo`, `servicio-vueltas`, `descarga` y `exportar` en «Frontend Angular», y de `Ritmo` en el backend (C3).

## 7. Tests

Comandos: `cd backend && ./mvnw -B clean test` · `cd frontend && ng test --watch=false`. Sin hora real ni `sleep` (C11).

| Cubre | Test |
| --- | --- |
| RF-7, RB-22 | `HistorialVueltasTest`: `marcaBoxesEnLaVueltaQueSeRecorre`, `marcaEntradaYSalidaSiElPitCruzaLaLinea`, `boxesSinDatoNoMarca`, `laVersionSubeConCadaCambio` |
| RF-1 a RF-3, RB-22 | `RitmoTest`: `medianaConCantidadPar`, `el107ExactoCuenta`, `excluyeBoxesYSinTiempo`, `promediaLasUltimasCinco`, `conMenosDeCincoPromediaLasQueHay`, `sinVueltasQueCuentenNoHayRitmo`, `recalculaAlBorrarLaMasVieja` |
| RF-10 | `FotoTest`: `llevaRitmoYVersion`, `cuentaLosReinicios` |
| RF-19, RF-27, RB-23, RNF-3, RNF-4 | `ControladorEstadoTest`: `entregaLasVueltasDeLosAutosConNombre`, `vueltasDeSalaInactiva`, `vueltasTieneSuPropioLimite`, `vueltasNoLlevaLaClave` |
| RF-1, RF-2 | `tabla.spec.ts` |
| RF-4 a RF-11, RF-13, RF-18 | `panel-piloto.spec.ts`, `servicio-vueltas.spec.ts` |
| RF-12, RF-14 a RF-17 | `grafico.spec.ts`, `grafico-ritmo.spec.ts` |
| RF-19 a RF-26 | `exportar.spec.ts`, `descarga.spec.ts` |
| RNF-5 | `textos.spec.ts` |

**A mano:** RNF-1 con el simulador; RNF-2 en Chrome a 360, 600, 1000 y 1280 px; el CSV en Excel en español (RF-23, RF-24); y una sesión en AC comparando marcas de boxes y ritmo.

## 8. Riesgos

- **RNF-1:** si el juego cambia `ultima` antes que `vueltas`, la vuelta se registra recién al subir `vueltas`. Se ve en la prueba en AC.
- **Boxes:** la app marca boxes con el pit lane o el box; hay que confirmar en AC que un paso sin detenerse se informa.
- **`correr_app.py`:** si el simulador no genera paradas en boxes, las marcas se prueban con tests y en AC.

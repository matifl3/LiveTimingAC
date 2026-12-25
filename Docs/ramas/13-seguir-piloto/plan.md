# Plan 13 — Seguir a un piloto

**Spec:** [spec.md](spec.md) (aprobada el 2026-12-25) · **Constitución:** [constitucion.md](../../constitucion.md) · **Plan maestro:** [plan.md](../../plan.md)

Todo es frontend. No cambian el backend, la app, el protocolo ni `package.json` (RNF-4, C1). `servicio-sala` tampoco cambia: lo nuevo solo lee sus señales `foto` y `problema`.

## 1. Recorrido

```
servicio-sala (foto, problema)
   └─> servicio-seguimiento ── seguimiento.ts  (a quién sigo)
                            ├─ tendencia.ts    (mediciones por vuelta)
                            └─ eventos.ts      (feed)
          └─> pantalla-sala ── barra-seguimiento · tabla · feed-eventos | panel-piloto
```

## 2. Archivos (en `frontend/src/app/`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `seguimiento.ts` | nuevo | Funciones puras: leer `?piloto`, decidir el seguido y elegir vecinos. | RF-4 a RF-6, RF-8, RF-10, RF-16 |
| `tendencia.ts` | nuevo | Funciones puras: mediciones y diferencia. | RF-11 a RF-15, RF-17 |
| `eventos.ts` | nuevo | Funciones puras: detectar eventos, esperar 3 s y recortar. | RF-18, RF-19, RF-21, RF-23 |
| `servicio-seguimiento.ts` | nuevo | Guarda el estado de las tres, reconoce interrupciones y reinicios, maneja el temporizador y la dirección. | RF-1, RF-2, RF-8, RF-9, RF-15, RF-19, RF-24, RF-25 |
| `barra-seguimiento.ts`, `.html`, `.css` | nuevo | Arriba de la tabla: seguido, botón, aviso y vecinos. | RF-2, RF-3, RF-8, RF-11, RF-16, RF-17 |
| `feed-eventos.ts`, `.html`, `.css` | nuevo | Lista de eventos, filtro y cerrar. | RF-20, RF-22, RF-23, RF-26 |
| `pantalla-sala.ts`, `.html`, `.css` | cambia | Entrada `piloto`, marca de la fila, botón «Eventos» y un solo lugar para panel o feed. | RF-4, RF-7, RF-22 |
| `panel-piloto.ts`, `.html`, `.css` | cambia | Botón «Seguir» o «Dejar de seguir». | RF-1, RF-2, RF-3 |
| `textos.ts` | cambia | Textos nuevos. | RNF-3 |

Documentos: `Docs/plan.md` (una fila por módulo nuevo, C3), spec general (seguir y feed, sin aviso sonoro) y `Docs/task.md` (fila 13 sin aviso sonoro).

## 3. Funciones puras

El «hoy» es `ahora` (ms), siempre por parámetro. Ninguna lee el reloj, la dirección ni el DOM.

```ts
// seguimiento.ts
leerLugar(valor: string | string[] | undefined): number | null
actualizarSeguido(seguido: Seguido | null, lugar: number | null, filas: AutoEstado[])
  : { seguido: Seguido | null; perdido: string | null }      // Seguido = { i, piloto | null }
vecinos(filas: AutoEstado[], i: number): { adelante?: Vecino; atras?: Vecino }

// tendencia.ts
medir(estado: Tendencia, sala: EstadoSala, i: number): Tendencia
describir(lado: 'adelante' | 'atras', cambio: number | null): string

// eventos.ts
detectar(registro: Registro, filas: AutoEstado[], ahora: number): Registro
proximoVencimiento(registro: Registro): number | null
sinBase(registro: Registro): Registro     // conserva los eventos, olvida con qué comparar
visibles(registro: Registro, solo: Seguido | null): Evento[]
```

## 4. Algoritmos

### 4.1 Lugar y seguido (RF-4 a RF-10)

```
leerLugar(valor):
  texto = primero de valor si es lista
  devolver Number(texto) si texto cumple ^(0|[1-9][0-9]*)$, si no null

actualizarSeguido(seguido, lugar, filas):
  si lugar es null: nada seguido
  si seguido no es del lugar: seguido = {i: lugar, piloto: null}
  fila = filas[lugar]
  si no hay fila o su piloto está vacío: devolver seguido            # esperar (RF-5)
  si seguido.piloto es null: devolver {i: lugar, piloto: fila.piloto}
  si seguido.piloto != fila.piloto: devolver nada, perdido = seguido.piloto   # RF-8
  devolver seguido
```

Con `perdido`, el servicio quita `?piloto` de la dirección y deja el aviso.

### 4.2 Vecinos y tendencia (RF-11 a RF-17)

```
vecinos(filas, i):
  conectados = filas en orden de posicion sin las desconectadas
  si i no está: ninguno
  adelante = el anterior, con intervalo = fila[i].intervalo
  atras    = el siguiente, con intervalo = atras.intervalo

medir(estado, sala, i):
  si sala.tipo != 2 o no hay fila o fila.vueltas es null: estado vacío
  si estado.vueltas es null o fila.vueltas < estado.vueltas o > estado.vueltas + 1:
      estado vacío con vueltas = fila.vueltas
  para cada lado:
      si cambió el vecino (i o piloto) respecto del guardado: olvidar ese lado
      si fila.vueltas == estado.vueltas + 1:
          valida = hay intervalo, ninguno de los dos en boxes ni viejo
          cambio = (valida y hay anterior) ? intervalo - anterior : null
          anterior = valida ? intervalo : null
  guardar vueltas = fila.vueltas

describir(lado, cambio):
  null -> «—»;  |cambio| < 100 -> «sin cambios»
  cambio < 0 -> adelante «se acerca», atrás «se le acerca»
  cambio > 0 -> adelante «se aleja»,  atrás «se le aleja»
  + « X.X s por vuelta», con X.X = redondeo(|cambio| / 100) / 10
```

### 4.3 Eventos (RF-18, RF-19, RF-21)

```
detectar(registro, filas, ahora):
  si no hay base: base = filas; minimo = menor mejor de filas; sin eventos
  para cada fila:
      antes = base[fila.i]
      si no hay antes o cambió el piloto: antes = fila; seguir con la próxima
      si fila.mejor y (minimo es null o fila.mejor < minimo): «mejor de la sala»
      si no, si antes.mejor y fila.mejor < antes.mejor: «mejor personal»
      si antes.estado == en_pista y fila.estado == boxes: «entró a boxes»
      si antes.estado != desconectado y fila.estado == desconectado: «se desconectó»
      si fila.estado == desconectado: registrada = posicion; candidata = null
      si no, si fila.posicion == antes.registrada: antes.candidata = null
      si no, si antes.candidata?.posicion != fila.posicion: candidata = {posicion, desde: ahora}
      si no, si ahora - candidata.desde >= 3000: «de X.º a Y.º»; registrada = posicion
  minimo = menor entre minimo y los mejor de filas
  cada piloto (clave i + nombre) conserva sus últimos 50

visibles(registro, solo): juntar (o solo los de `solo`), del más nuevo al más viejo, máximo 50
```

### 4.4 Interrupciones y reinicios (RF-9, RF-15, RF-24, RF-25)

El servicio corre esto con un `effect` sobre `foto` y `problema`:

```
(siempre) si hay sala abierta: actualizarSeguido
interrumpida = problema es sin_conexion o sala_llena,
               o no hay foto, o su estado no es activa
si interrumpida:
    fotoVieja = foto; registro = sinBase(registro); tendencia vacía
    si foto es inactiva: registro vacío
    salir
si foto === fotoVieja: salir          # es anterior al corte: no sirve de base
si foto.reinicios cambió: registro vacío; tendencia vacía
registro = detectar(registro, filas, Date.now())
tendencia = medir(tendencia, foto, seguido.i)
programar un temporizador para proximoVencimiento(registro), que vuelve a correr detectar
```

`fotoVieja` hace falta porque al reconectar `servicio-sala` borra el problema antes de que llegue una foto nueva: sin esa comprobación, la foto anterior al corte sería la base y el corte generaría eventos (RF-24).

`finalizada` se trata como interrupción: solo se llega desde `sin_datos` y no debe generar eventos.

## 5. Interfaz

- **Dirección:** `piloto` llega como entrada del componente, igual que `codigo`. Seguir y dejar de seguir navegan con `replaceUrl` (RF-1, RF-2). Un valor no válido se ignora y queda en la dirección (RF-6).
- **Barra** (dentro de `.sala`, arriba de la tabla): «Siguiendo a {nombre}» o «esperando al lugar N», con «Dejar de seguir». En carrera, debajo, un renglón por vecino: «Adelante: {nombre} +0.8 · se acerca 0.4 s por vuelta». Los nombres se cortan con `…`. El aviso de RF-8 sale en el mismo lugar, con botón para cerrarlo.
- **Fila seguida** (RF-7): `★` delante del nombre y borde izquierdo. La fila con el panel abierto conserva su fondo celeste.
- **Botón «Eventos»:** en la cabecera de la sala.
- **Panel o feed:** un solo lugar. `pantalla-sala` cierra uno al abrir el otro; el feed usa la misma disposición que el panel (22rem al costado desde 1000 px; pantalla completa por debajo).
- **Feed:** título, casilla «Solo {nombre}» si hay seguido, y lista «hh:mm:ss texto», con los del seguido marcados con `★`.
- Los textos salen de `TEXTOS` y los nombres se muestran con interpolación, nunca como HTML.

## 6. Decisiones

| # | Decisión | Por qué | Alternativa descartada |
| --- | --- | --- | --- |
| D32 | **Eventos y tendencia se calculan en el navegador.** | La foto ya trae todo y el feed es por pestaña. | Que el backend publique eventos: cambia el contrato y guarda estado por espectador (RNF-4). |
| D33 | **El seguido vive en la dirección**, con `replaceUrl`. | Se comparte y sobrevive a recargar; `localStorage` es solo para la última sala (C4). | `localStorage`. |
| D34 | **Funciones puras más un servicio con el estado.** | Las reglas se prueban sin DOM ni temporizadores. | Todo dentro de `pantalla-sala`: ya carga la tabla y el panel. |
| D35 | **Un temporizador solo para la espera de 3 s.** | STOMP publica solo si algo cambió: sin él, el cambio podría no anotarse. | Un `setInterval` permanente. |
| D36 | **La marca del seguido es un símbolo y un borde.** | Se ve sin color y no choca con el fondo de la fila abierta (RF-7). | Solo color de fondo. |

## 7. Tests

Comando: `cd frontend && npx ng test --watch=false`. Temporizadores falsos, sin esperas reales (C11).

| Cubre | Test |
| --- | --- |
| RF-4 a RF-6, RF-8, RF-10, RF-16 | `seguimiento.spec.ts`: lugares válidos e inválidos, espera, cambio de nombre, desconectado sin vecinos, líder y último |
| RF-11 a RF-15, RF-17 | `tendencia.spec.ts`: acerca y aleja de los dos lados, 99 y 100 ms, boxes, dato viejo, cambio de vecino, salto de vueltas y práctica |
| RF-18, RF-19, RF-21, RF-23 | `eventos.spec.ts`: los cinco textos, 2999 y 3000 ms, vuelta a la registrada, tercera posición, desconectado sin cambio de posición, tope de 50 y filtro |
| RF-1, RF-2, RF-9, RF-24, RF-25 | `servicio-seguimiento.spec.ts`: dirección sin sumar historial, corte y reconexión sin eventos, `sin_datos`, reinicio, inactiva |
| RF-2, RF-3, RF-8, RF-11, RF-17 | `barra-seguimiento.spec.ts` |
| RF-20, RF-22, RF-23, RF-26 | `feed-eventos.spec.ts` |
| RF-1, RF-4, RF-7, RF-22 | `pantalla-sala.spec.ts` y `panel-piloto.spec.ts` |
| RNF-3 | `textos.spec.ts` |

**A mano, en Chrome con el simulador en carrera:** RNF-1; RNF-2 a 360, 600, 1000 y 1280 px con nombres de 64 caracteres; RF-22 a 999 y 1000 px. **RNF-4:** `git diff --stat developer` sin cambios en `backend/`, `AppPython/` ni `package.json`.

## 8. Riesgos

- **Gap por mini-sectores:** al subir `vueltas`, el intervalo puede ser el del último borde cruzado. La diferencia entre vueltas sigue siendo comparable.
- **Simulador:** no corta la conexión ni reinicia la sala por sí solo; eso se prueba con los tests.

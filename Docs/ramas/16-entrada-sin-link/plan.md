# Plan: Entrada sin link

**Rama:** `feature/entrada-sin-link`  
**Estado:** aprobado (2026-12-26)  
**Ver también:** [Spec](spec.md) · [Constitución](../../constitucion.md) · [Plan maestro](../../plan.md)

El backend le asigna un PIN a cada sala, lo manda en el ack y ofrece dos consultas nuevas: las salas de la red de quien pregunta y la sala de un PIN. La página decide a dónde entrar, recuerda la última sala y suma la pantalla de inicio. La app muestra el PIN. Lo que depende de la prueba en AC está marcado con **(T-153)**.

## 1. Lo que se encontró en el código

| Hallazgo | Consecuencia |
| --- | --- |
| La app abre un socket solo IPv4 (`AF_INET`). | La IP del emisor siempre es IPv4: quien navega por IPv6 nunca coincidiría. Lo resuelve D3, en el despliegue. |
| `EmisorAcks` y `ReceptorUdp` escriben la IP del emisor en el log cuando fallan. | Va contra RNF-1. Se saca de esos dos mensajes. |
| `ng serve`, y Caddy cuando sirve una página única, pueden contestar `index.html` con 200 a un archivo que no existe. | Para saber si el zip está publicado no alcanza con el 200: se mira también el tipo de contenido (D8). |
| `servicio-seguimiento` conserva los demás parámetros de la dirección. | Seguir a un piloto no borra la marca `?red=1`. Se cubre con un test. |
| La foto ya trae la fila del lugar 0, con su nombre, la pista, el tipo y los autos. | La lista de salas sale de la foto: `Sala` no necesita datos nuevos para eso. |

## 2. Protocolo

Se agrega un campo; no se renombra ni se quita nada (C6).

| Paquete | Campo | Valor | RF |
| --- | --- | --- | --- |
| `ack` | `pin` | texto de 6 dígitos, con los ceros de adelante: `{"t":"ack","seq":N,"pin":"012345"}` | RF-14 |

Una app vieja ignora los campos extra (ya tiene su test) y una app nueva muestra `—` si el campo falta (RNF-3). El tope de un ack por segundo no cambia.

## 3. REST

| Pedido | Respuesta | Límite | RF |
| --- | --- | --- | --- |
| `GET /api/red/salas` | 200 con una lista, quizás vacía, de `{codigo, piloto, pista, tipo, autos}` | 60 por minuto por IP, propio | RF-1, RF-11 |
| `POST /api/pin` con `{"pin":"012345"}` | 200 con `{codigo}`; 404 si no es de ninguna sala; 400 si no son 6 dígitos; 429 por límite | 5 por minuto por red y 50 en total | RF-15 a RF-18 |

El estado de la sala recordada se pide con `/api/salas/{código}/estado`, que ya existe. Ninguna respuesta lleva la clave, el PIN ni la IP (RNF-1).

## 4. Archivos

### App (`AppPython/apps/python/LiveTiming`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `lt/emisor.py` | se modifica | Guarda el PIN del último ack válido; `None` si no trajo 6 dígitos. | RF-14, RNF-7 |
| `lt/ventana.py` | se modifica | Línea «PIN: 012345» debajo del link; «link temporal» baja un renglón. | RF-14 |
| `LiveTiming.py` | se modifica | Le pasa el PIN a la ventana, solo con conexión. | RF-14 |
| `README.md` | se modifica | Campo `pin` y línea nueva de la ventana (C6). | — |

### Backend (`ac.livetiming`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `soporte/Direcciones` | nuevo | La IP del navegador (sale de `ControladorEstado`, RB-20) y la red de una IP (RB-30). | RF-1, RF-17, RNF-4 |
| `salas/Sala` | se modifica | Guarda su PIN, fijo desde que se crea (RB-28). | RF-13 |
| `salas/RegistroSalas` | se modifica | Elige el PIN al crear la sala y arma `Entradas` con las fotos del `Tick`. | RF-1, RF-11, RF-13 |
| `salas/ProcesadorPaquetes` | se modifica | Pide el ack con el PIN de la sala y publica `Entradas`. | RF-14 |
| `recepcion/EmisorAcks` | se modifica | Escribe `pin` en el ack. Saca la IP del log. | RF-14, RNF-1 |
| `recepcion/ReceptorUdp` | se modifica | Saca la IP del log. | RNF-1 |
| `publicacion/SalaCercana` | nuevo, `record` | Una fila de la lista, armada desde la foto. RB-30. | RF-11 |
| `publicacion/Entradas` | nuevo, `record` | Copia inmutable de PIN → código y red → salas. Uso interno: nunca se serializa. RB-29, RB-30. | RF-1, RF-15 |
| `publicacion/PublicadorEstado` | se modifica | Guarda las `Entradas` que lee REST, como las fotos. | RF-1, RF-15 |
| `publicacion/ControladorEntrada` | nuevo | Los dos pedidos de la sección 3, con sus límites. RB-29, RB-30. | RF-1, RF-11, RF-15 a RF-18 |
| `soporte/ContadoresDiagnostico` | se modifica | `pin_fallidos` y `pin_limitados`. | RF-18 |

### Frontend (`frontend/src/app`)

| Archivo | Cambio | Responsabilidad | RF |
| --- | --- | --- | --- |
| `app.routes.ts` | se modifica | La raíz va a `pantalla-entrada` e `/inicio` a `pantalla-inicio`; lo desconocido sigue en «link inválido». | RF-1, RF-7 |
| `entrada.ts` | nuevo | Funciones puras: a dónde entrar, limpiar el PIN y armar el link. | RF-1, RF-8, RF-15 |
| `sala-recordada.ts` | nuevo | Lee y guarda el último código en `localStorage`; un error es «no hay». | RF-4 a RF-6 |
| `servicio-entrada.ts` | nuevo | Los pedidos REST de la entrada y la comprobación del zip. | RF-1, RF-2, RF-11, RF-12, RF-15 a RF-17 |
| `pantalla-entrada.{ts,html}` | nuevo | «buscando tu sala», decide y redirige. | RF-1 a RF-3 |
| `pantalla-inicio.{ts,html,css}` | nuevo | Qué es, PIN, salas de tu red y «Soy piloto». | RF-2, RF-9 a RF-12, RF-15 a RF-17 |
| `barra-sala.{ts,html,css}` | nuevo | Arriba de toda sala: «Ir al inicio», «Copiar link» y el aviso de entrada por red. | RF-7, RF-8, RF-19 |
| `pantalla-sala.{ts,html}` | se modifican | Muestra la barra en todos los estados y recuerda la sala si no lleva la marca. | RF-4, RF-5, RF-7, RF-8, RF-19 |
| `textos.ts`, `estado-sala.ts` | se modifican | Textos nuevos (RNF-6) y el tipo `SalaCercana`. | RF-9, RF-11 |

### Pruebas

| Archivo | Cambio |
| --- | --- |
| `AppPython/tests/listener.py` | Manda un PIN fijo en el ack; `--sin-pin` imita a un backend viejo. |
| `AppPython/tests/test_pin.py` | nuevo |

## 5. Funciones y algoritmo

### PIN (RB-28)

```
elegirPin(usados, azar):                      # pura; azar se inyecta (C11)
  repetir: pin = azar(0..999999) con 6 dígitos y ceros adelante
  hasta que no esté en usados                 # 200 salas como máximo sobre un millón

crear(clave, ip): ... nueva Sala(clave, ip, elegirPin(pines de las salas que existen, azar), ...)
```

En producción `azar` es `SecureRandom`. El PIN no se escribe en el log.

### Red de una IP (RB-30)

```
red(ip):                                      # pura
  loopback (127.x o ::1)     -> «local»       # para probar en una sola PC
  IPv4, o IPv4 dentro de IPv6 -> la dirección IPv4
  IPv6                        -> los primeros 64 bits
  no se entiende              -> sin red      # nunca coincide
```

La IP del navegador sale de `X-Forwarded-For` solo si la conexión viene del proxy local, como hoy (RNF-4).

### Entradas, en cada Tick

```
entradas(fotos):                              # hilo escritor (C5)
  porPin = pin -> código de cada sala que existe
  porRed = red(ip del emisor) -> SalaCercana de cada foto activa o sin_datos,
           ordenadas por piloto, sin nombre al final, y después por código
SalaCercana.de(foto):                         # pura
  piloto = el de la fila con i = 0, o null si no está (T-153)
  pista, tipo, cantidad de filas
publicar: vueltas, anteriores, entradas y al final las fotos
```

### Entrar con PIN (RB-29)

```
POST /api/pin:
  límite de 5 por red(ip)   -> si no pasa: pin_limitados, 429     # corta antes del total
  límite de 50 en total     -> si no pasa: pin_limitados, 429
  no son 6 dígitos          -> 400                                # la página nunca lo manda
  porPin no lo tiene        -> pin_fallidos, 404
  si no                     -> 200 con el código
```

Son dos `LimitadorVentana` de 1 minuto, los de siempre. Si la IP no se entiende, la clave del límite es el texto de la conexión.

### Decidir a dónde entrar

```
decidir(recordada, estadoRecordada, deTuRed):                     # RF-1; pura
  recordada y su estado es activa o sin_datos -> sala(recordada)
  deTuRed tiene una                           -> sala(esa, con marca de red)
  deTuRed tiene varias                        -> inicio
  recordada                                   -> sala(recordada)
  si no                                       -> inicio

pantalla-entrada:                                                 # RF-2, RF-3
  recordada = leer()
  pedir a la vez deTuRed y, si hay recordada, su estado; 3 s como máximo
  todo bien -> decidir(...)
  algo falló -> sala(recordada) si hay; si no, inicio
  navegar reemplazando la entrada del historial
```

`limpiarPin(texto)` quita los espacios y devuelve 6 dígitos o `null`. `linkDeSala(origen, código)` da `origen/s/código`, sin parámetros.

### Recordar (RF-4, RF-5)

Hay un solo lugar que guarda: `pantalla-sala`, cuando el código es válido y la dirección no trae `red=1`. Link, PIN y lista llegan ahí sin la marca, así que los tres quedan cubiertos.

### App

```
al aceptar un ack: pin = ack.pin si es texto de 6 caracteres 0-9; si no, None
ventana: «PIN: » + (pin si está conectado y no es None; si no «—»)
```

## 6. Interfaz

- **Entrada:** solo «buscando tu sala», hasta 3 s.
- **Barra de la sala**, arriba de todo y en todos los estados: «Ir al inicio» y «Copiar link», que no está con un link inválido. Al copiar, «link copiado» al lado, anunciado a los lectores de pantalla. Si el navegador no deja copiar, aparece el link en un campo de solo lectura, ya seleccionado. Con la marca de red: «Entraste por tu red» y, si hay otra sala recordada, «Volver a tu sala».
- **Inicio**, en una columna:
  1. Título y qué es el sitio.
  2. «Volver a tu sala», si hay una recordada que no está en la lista.
  3. «Salas de tu red», solo si hay: cada una es un enlace con `Ana · monza · Carrera · 20 autos`, y «tu sala» si es la recordada.
  4. El PIN: un campo con teclado numérico en el celular y el botón «Entrar». El mensaje de error va debajo, ligado al campo, y no se borra lo escrito.
  5. «Soy piloto»: los pasos, la descarga o «descarga disponible próximamente», y el aviso para quien transmite.
- **Sin conexión:** si el pedido de la lista falla al abrir el inicio, arriba va «sin conexión» con «Reintentar», que abre la página principal.
- **Celular:** todo en una columna; el botón del PIN baja de renglón si no entra (RNF-5).

## 7. Decisiones

| # | Decisión | Por qué | Alternativa descartada | RF |
| --- | --- | --- | --- | --- |
| D1 | La marca de red va en la dirección, `?red=1`. | Sobrevive a recargar, a un marcador y a otra pestaña sin guardar nada (C4). | `sessionStorage` o el historial: no pasan a otra pestaña, y es un dato guardado más. | RF-5, RF-19 |
| D2 | `/inicio` es una ruta aparte. | Nunca redirige, sin casos especiales. | Un parámetro en la raíz. | RF-7 |
| D3 | En la rama 11 el dominio se publica solo con IPv4 (registro A, sin AAAA). | El navegador y el juego salen los dos por IPv4 y coinciden. Se anota como requisito del despliegue. | Que la app mande también por IPv6: cambia la app ya probada y duplica paquetes. | RF-1 |
| D4 | Comparar igual por /64 en IPv6. | Lo pide la spec y el límite de intentos lo necesita: con la IP entera, una sola casa tendría intentos casi infinitos. | Solo IPv4: si algún día hay AAAA, el límite del PIN no serviría. | RF-17 |
| D5 | El PIN se manda por `POST`, en el cuerpo. | En la dirección quedaría en el historial y en el log del proxy (RNF-1). | `GET /api/pin/012345`. | RF-15 |
| D6 | REST lee `Entradas`, una copia inmutable por `Tick`. | Nadie más que el hilo escritor toca las salas (C5). Un PIN nuevo sirve a los 250 ms como máximo. | Que REST lea `RegistroSalas`. | RF-1, RF-15 |
| D7 | Dos pedidos chicos en la entrada, en vez de uno que decida en el backend. | Reusa `/estado`, y la regla queda en una función pura fácil de probar. | `GET /api/entrada?recordada=…`. | RF-1 |
| D8 | El zip se comprueba con `HEAD /descargas/LiveTiming.zip`: vale solo un 200 con tipo de contenido `zip`. | Una página única contesta 200 con `index.html`. | Una variable de configuración, que puede no coincidir con el archivo. | RF-12 |
| D9 | «sin conexión» en el inicio sale de su propio pedido, no de lo que falló en la entrada. | No hay que pasar estado entre pantallas. Si la red volvió en el medio, se ve la lista en vez de un aviso viejo. | Un parámetro `?error=1`. | RF-2 |
| D10 | La lista muestra el nombre del lugar 0 **(T-153)**. | No cambia el protocolo. | **De reserva si no se cumple:** la app suma `propio` al `sesion`, acordado antes (C6). Solo cambia `SalaCercana.de`. | RF-11 |

## 8. Tests

Los límites se prueban con su valor exacto (C9) y con `RelojFalso` (C11).

| Test | Qué prueba | RF |
| --- | --- | --- |
| App: `test_pin.py` | Con PIN, con ceros adelante, sin PIN, número en vez de texto, 5 y 7 dígitos, dígitos no ASCII; sin conexión y al volver | RF-14, RNF-3, RNF-7 |
| `DireccionesTest` (nuevo) | IPv4, IPv4 en IPv6, /64 igual y distinta, loopback, texto que no es una IP; los casos de `X-Forwarded-For` de hoy | RF-1, RF-17, RNF-4 |
| `RegistroSalasTest` | PIN de 6 dígitos, con ceros, repetido que se vuelve a sortear; el reinicio lo conserva y la sala recreada tiene otro | RF-13 |
| `EntradasTest` (nuevo) | Activa y sin datos están, finalizada no; dos en la misma red y su orden; cambio de IP del emisor; piloto del lugar 0, vacío y ausente | RF-1, RF-11 |
| `EmisorAcksTest`, `ProcesadorPaquetesTest` | El ack lleva el PIN de su sala; un error no escribe la IP | RF-14, RNF-1 |
| `ControladorEntradaTest` (nuevo) | 200, 404, 400; el quinto pasa y el sexto no, aunque sea correcto; el 50 pasa y el 51 no; lo rechazado por red no gasta del total; contadores; ni clave, ni PIN, ni IP en la respuesta | RF-11, RF-15 a RF-18, RNF-1 |
| `entrada.spec.ts` (nuevo) | Las cinco ramas de RF-1 con cada estado de la recordada; PIN con espacios, corto y largo; link sin parámetros | RF-1, RF-8, RF-15 |
| `sala-recordada.spec.ts` (nuevo) | Guardar, reemplazar, valor inválido, navegador que no deja leer o escribir | RF-4, RF-6 |
| `pantalla-entrada.spec.ts` (nuevo) | Redirige, marca de red, error, 429 y demora de 3 s; volver atrás no redirige | RF-1 a RF-3 |
| `pantalla-inicio.spec.ts` (nuevo) | Lista, «tu sala», actualización a los 10 s y que falla; PIN bueno, malo, limitado y sin red; zip publicado, ausente e `index.html` en su lugar; «Reintentar» | RF-2, RF-9 a RF-12, RF-15 a RF-17 |
| `barra-sala.spec.ts` (nuevo), `pantalla-sala.spec.ts` | La barra en cada estado; copiar, y sin permiso para copiar; recuerda por link y no con la marca, tampoco al seguir a un piloto; «Volver a tu sala» | RF-4, RF-5, RF-7, RF-8, RF-19 |

RNF-2 lo cubren los tests actuales del límite de espectadores, porque el PIN solo devuelve el código.

Comandos:

- App, desde `AppPython/`: `python -m unittest discover -s tests` y `python tests/check_py33.py`; además `listener.py` con `correr_app.py`.
- Backend, desde `backend/`: `./mvnw -B clean test`.
- Frontend, desde `frontend/`: `npx ng test --watch=false`.
- A mano: Chrome a 360, 600, 1000 y 1280 px con el simulador y solo con el teclado (RNF-5); dentro de AC, que la línea del PIN se lea completa, `—` incluido. RNF-7 se comprueba con `git diff` de `pom.xml` y `package.json`.

## 9. Qué le deja a la rama 11

- Publicar el zip en `/descargas/LiveTiming.zip` con tipo de contenido `zip`.
- Dominio solo con registro A (D3).
- Que Caddy sirva `index.html` en `/inicio` y en `/s/…`.
- `navigator.clipboard` necesita HTTPS: hasta entonces, fuera de `localhost`, «Copiar link» muestra el link para copiarlo a mano.

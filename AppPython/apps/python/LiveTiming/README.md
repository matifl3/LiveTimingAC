# LiveTiming (app de Python para Assetto Corsa)

Lee todos los autos de la sesión y los manda por UDP (JSON compacto) a un backend.
Primera pieza de un live timing web (backend Spring Boot + front Angular, aparte).

## Estructura

```
apps/python/LiveTiming/
  LiveTiming.py     acMain / acUpdate / acShutdown
  config.ini        host, port, send_interval, max_bytes, diagnostico, link_base
  link.txt          link de la sala (se genera al iniciar)
  lt/config.py      lee config.ini, genera/persiste la clave (sala.txt), arma el link
  lt/lector.py      ÚNICO módulo que importa ac y acsys (datos + log + UI)
  lt/emisor.py      JSON, UDP no bloqueante, partición en datagramas, acks
  lt/ventana.py     ventana de estado (dibuja a través del lector)
  stdlib64/         _socket.pyd de Python 3.3 x64 (socket.py ya viene en python33.zip de AC)
tests/              (fuera de la carpeta de AC)
  fake_ac/          ac y acsys falsos que simulan una carrera
  correr_app.py     corre la app real con el ac falso (= emisor simulado)
  test_*.py         tests automáticos (unittest)
  listener.py       backend UDP de prueba: imprime paquetes y responde ack
  check_py33.py     detecta sintaxis que Python 3.3 no soporta
```

## Instalación

1. Copiar la carpeta `apps/python/LiveTiming` a
   `<Steam>\steamapps\common\assettocorsa\apps\python\LiveTiming`
   (o comprimir la carpeta `apps` en un zip y arrastrarlo a Content Manager).
2. Poner `_socket.pyd` (Python 3.3, 64 bits) en `stdlib64/` (ver `stdlib64/README.txt`).
3. Editar `config.ini`: `host`/`port` del backend y `link_base` del front.
4. Activar la app en Content Manager (ajustes de AC → apps de Python → *LiveTiming*).
   En pista, abrirla desde la barra de apps de la derecha.

El log queda en `Documentos\Assetto Corsa\logs\py_log.txt` (líneas `[LiveTiming]`).

## Clave de la sala y link

La clave (32 caracteres `0-9a-f`) se genera sola la primera vez y se guarda en
`%APPDATA%\LiveTiming\sala.txt`, fuera de la carpeta de la app.

- **Reinstalar** (con un zip o borrando la carpeta de la app) conserva la clave y el
  link. El `config.ini` del zip sí pisa al instalado: hay que revisar `host` y `port`.
- **Desde una versión anterior:** si `sala.txt` no existe y `config.ini` todavía tiene
  `sala=`, la clave se copia a `sala.txt` y se vacía en `config.ini`. El link cambia
  igual, porque el código pasó de 8 a 16 caracteres.
- **Cambiar de link:** borrar `sala.txt`.
- Si la clave guardada no es válida, se genera otra y se avisa en el log.
- Si `sala.txt` no se puede leer o escribir, la ventana muestra **link temporal**: el
  link puede no ser el mismo la próxima vez. Un archivo que no se puede leer no se pisa.

El archivo tiene la clave completa: no hay que compartirlo. Se comparte el link.

## Ventana

- **Conectado** (verde) si llegó un ack en los últimos 5 s; si no, **Sin conexión**
  (rojo) con el motivo: `esperando ack`, `sin ack hace N s`, `no resuelve el host`,
  `red no disponible`, `falta _socket.pyd` o `UDP no disponible`.
- Paquetes enviados y acks recibidos.
- Cantidad de autos (slots que informa `getCarsCount`).
- Link de la sala, en su propia línea: `link_base` (se le agrega la `/` final si
  falta) + los primeros 16 caracteres de la clave. También queda en `link.txt`.
- **link temporal**, solo si la clave no se pudo guardar o leer.

## Red

El DNS se resuelve al abrir el socket. Si falla (al resolver, crear o enlazar), se
reintenta a los 5, 10, 20 y 40 s del fallo anterior y después no se intenta más hasta
la próxima sesión. La resolución bloquea: el juego puede trabarse un momento en esos
intentos. `falta _socket.pyd` no se reintenta. El log anota la primera falla, los
cambios de causa y el éxito. Con el socket ya abierto no se vuelve a resolver: si
cambia la IP del backend, hay que reiniciar la sesión.

## Qué manda y cuándo

- `timing` cada `send_interval` (0,5 s).
- `sesion` al iniciar, cuando cambia la pista, el layout, el tipo de sesión, la
  cantidad de autos **o algún piloto/auto de un slot** (alguien que entra o sale),
  y además cada 5 s como heartbeat.
- `acUpdate` solo acumula `deltaT`; el trabajo real se hace cada 0,5 s y todo
  está dentro de try/except (los errores van al log, una vez cada 500).

## Protocolo

Un datagrama UDP = un objeto JSON ASCII de como máximo `max_bytes` (1200).
Campos comunes: `t`, `sala`, `emisor` (id aleatorio por arranque, 8 hexadecimales en minúscula), `seq` (sube de
a 1 por datagrama). Si los autos no entran en uno, se parten en varios con
`parte` (desde 0) y `partes` (total); cada parte tiene su propio `seq` y los
mismos campos de cabecera (`ts`, `pista`, etc.). Con 10 autos `timing` va en 2
partes; con 30, en 5.

```
{"t":"sesion","sala":"…","emisor":"53fd1060","seq":1,"pista":"monza","layout":"","tipo":2,"servidor":"","autos":[{"i":0,"piloto":"…","auto":"fw_audi_rs3_tcr_2024","equipo":""}]}
{"t":"timing","sala":"…","emisor":"53fd1060","seq":2,"ts":2453,"autos":[{"i":0,"pos":10,"posVivo":10,"vueltas":0,"spline":0.0572,"x":-171.0,"z":86.8,"vel":100.6,"actual":10800,"ultima":0,"mejor":0,"boxes":false,"conectado":true}]}
```

| Campo | Fuente en AC | Notas |
|---|---|---|
| `pos` | `getCarLeaderboardPosition` | empieza en 1; **solo cambia al cruzar la línea** |
| `posVivo` | `getCarRealTimeLeaderboardPosition` + 1 | orden en pista en vivo |
| `vueltas` | `CS.LapCount` | vueltas **completadas** |
| `spline` | `CS.NormalizedSplinePosition` | 0..1 |
| `x`, `z` | `CS.WorldPosition` | metros |
| `vel` | `CS.SpeedKMH` | km/h |
| `actual`, `ultima`, `mejor` | `CS.LapTime/LastLap/BestLap` | ms; 0 = sin dato |
| `boxes` | `isCarInPitline` o `isCarInPit` | |
| `tipo` | memoria compartida `acpmf_graphics` | -1 desconocido, 0 práctica, 1 qualy, 2 carrera, 3 hotlap, 4 time attack, 5 drift, 6 drag. Vale -1 hasta que `packetId` avanza (al conectarse puede haber datos viejos de la sesión anterior); el backend debe quedarse con el último `sesion` |
| `ts` | reloj de la app | ms desde que arrancó la app |

`null` = dato no disponible (función inexistente o error al leerla).
Ack del backend, al mismo origen: `{"t":"ack","seq":N}`.

La app solo cuenta un ack si llega de la IP y el puerto a los que envía, es un objeto
JSON con `t` igual a `ack` y `seq` entero, y ese `seq` ya se envió y es mayor que el
del último ack aceptado. Los campos extra se ignoran. El resto se descarta (también
todo datagrama de más de 2048 bytes) y el log anota el primero y cada 500, con el
motivo. Por eso el backend tiene que responder desde la misma IP a la que la app envía.

## Modo diagnóstico

Con `diagnostico=1` la app escribe en el log la versión de Python, el contenido de
`stdlib64`, `dir(ac)`, `dir(acsys.CS)`, qué funciones encontró (`DIAG OK`) o no
(`DIAG FALTA`), y a los 3, 18 y 33 s los valores crudos de los autos 0, 1 y el
enfocado.

Además anota lo que pasa al terminar una sesión, con el `ts` de la app:

- `DIAG FIN auto`: cada cambio de `RaceFinished`, vueltas o conexión de cualquier auto, y
  cuando se borra su mejor vuelta. Desde que termina el primero, también los de posición y boxes.
- `DIAG FIN sesion`: tiempo restante, total de vueltas, bandera y tipo, cada 10 s y al cambiar.

Una vez que todo anda, conviene `diagnostico=0`.

## Pruebas fuera del juego

```
python -m unittest discover -s tests           # tests automáticos
python tests/check_py33.py                     # sintaxis compatible con 3.3
python tests/listener.py                       # terminal 1: backend falso en :9600
python tests/correr_app.py                     # terminal 2: 20 autos durante 30 s
python tests/correr_app.py --autos 20 --segundos 0 --velocidad 4 --silencioso   # simulador continuo
python tests/correr_app.py --cambio 6          # simula cambio de sesión a los 6 s
python tests/listener.py --sin-ack             # para ver "Sin conexión"
python tests/listener.py --completo            # imprime el JSON entero
```

`correr_app.py` corre el `LiveTiming.py` real con el `ac` falso, simula la memoria
compartida (`--tipo 0|1|2`) y muestra el texto de la ventana cada 5 s. Guarda la clave
en la carpeta temporal del sistema (`--archivo-sala` para elegir otro archivo), así no
toca tu `%APPDATA%`.

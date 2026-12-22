# LiveTiming (app de Python para Assetto Corsa)

Lee todos los autos de la sesión y los manda por UDP (JSON compacto) a un backend.
Primera pieza de un live timing web (backend Spring Boot + front Angular, aparte).

## Estructura

```
apps/python/LiveTiming/
  LiveTiming.py     acMain / acUpdate / acShutdown
  config.ini        host, port, send_interval, max_bytes, diagnostico, link_base, sala
  link.txt          link de la sala (se genera al iniciar)
  lt/config.py      lee config.ini, genera/persiste la sala, arma el link
  lt/lector.py      ÚNICO módulo que importa ac y acsys (datos + log + UI)
  lt/emisor.py      JSON, UDP no bloqueante, partición en datagramas, acks
  lt/ventana.py     ventana de estado (dibuja a través del lector)
  stdlib64/         _socket.pyd de Python 3.3 x64 (socket.py ya viene en python33.zip de AC)
tests/              (fuera de la carpeta de AC)
  fake_ac/          ac y acsys falsos que simulan una carrera
  correr_app.py     corre la app real con el ac falso (= emisor simulado)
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

> Al reinstalar con un zip, el `config.ini` del zip pisa al instalado y, si trae
> `sala=` vacío, se genera una sala (y un link) nueva.

## Ventana

- **Conectado** (verde) si llegó un ack en los últimos 5 s; si no, **Sin conexión**
  (rojo) con el motivo: `esperando ack`, `sin ack hace N s` o `UDP no disponible`.
- Paquetes enviados y acks recibidos.
- Cantidad de autos (slots que informa `getCarsCount`).
- Link de la sala: `link_base` + los primeros 8 caracteres de la sala (también en `link.txt`).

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

## Modo diagnóstico

Con `diagnostico=1` la app escribe en el log la versión de Python, el contenido de
`stdlib64`, `dir(ac)`, `dir(acsys.CS)`, qué funciones encontró (`DIAG OK`) o no
(`DIAG FALTA`), y a los 3, 18 y 33 s los valores crudos de los autos 0, 1 y el
enfocado. Una vez que todo anda, conviene `diagnostico=0`.

## Pruebas fuera del juego

```
python tests/check_py33.py                     # sintaxis compatible con 3.3
python tests/listener.py                       # terminal 1: backend falso en :9600
python tests/correr_app.py                     # terminal 2: 20 autos durante 30 s
python tests/correr_app.py --autos 20 --segundos 0 --velocidad 4 --silencioso   # simulador continuo
python tests/correr_app.py --cambio 6          # simula cambio de sesión a los 6 s
python tests/listener.py --sin-ack             # para ver "Sin conexión"
python tests/listener.py --completo            # imprime el JSON entero
```

`correr_app.py` corre el `LiveTiming.py` real con el `ac` falso, simula la memoria
compartida (`--tipo 0|1|2`) y muestra el texto de la ventana cada 5 s.

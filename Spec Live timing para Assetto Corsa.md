# Spec: Live timing para Assetto Corsa

19 dic 2026 · @Matias

## Objetivo y alcance

Una página web que muestra en tiempo real posiciones, tiempos y diferencias de todos los pilotos de una sesión de Assetto Corsa (práctica, qualy o carrera), abierta con un link y sin instalar nada.

El caso principal: un piloto corre y un ingeniero, en otra PC y otra red, sigue la sesión desde el navegador. El piloto solo instala una app de Python dentro de AC y no necesita acceso al servidor dedicado.

El proyecto es solo live timing: sin base de datos, sin cuentas ni login, sin panel de admin. Todo el estado vive en memoria.

## Actores y flujo de uso

Piloto y espectador ven la misma página, de solo lectura; lo que cambia es lo que hace el piloto antes de abrirla.

| Actor | Qué hace | Qué necesita |
| --- | --- | --- |
| Piloto | Corre en AC con la app de Python y le pasa su link al ingeniero una sola vez | La app instalada desde Content Manager |
| Ingeniero o espectador | Abre el link en el navegador | Solo el link, sin login |

**Flujo del piloto**

1. Instala la app de Python (zip con `apps/python/LiveTiming/`) y la activa en AC.
2. Entra a una sesión. La app crea la sala con una clave aleatoria que queda guardada, así que el link es siempre el mismo.
3. Una ventana en el juego muestra Conectado o Sin conexión, paquetes enviados, acks, cantidad de autos y el link. El link también queda en `link.txt`.
4. Comparte el link con el ingeniero. No hace nada más durante la carrera.

**Qué ve quien abre el link**

- Con la sesión activa: cabecera con pista, tipo de sesión y tiempo restante, y la tabla de posiciones que se actualiza dos veces por segundo.
- Sin sesión activa: “sala no activa, esperando datos”, no un error.

## Arquitectura

*Diagram: Los datos viajan en un solo sentido, de AC al navegador (arquitectura · 3 bloques, datos en un sentido)*

La app manda UDP al backend, que guarda las salas en memoria y publica a los navegadores por WebSocket y REST; el ack de vuelta le permite a la app mostrar Conectado.

## Funcionalidades de la web

El MVP cubre la tabla en vivo de una sala; el mapa, el detalle por piloto y las extras quedan para V2.

**MVP**

1. Creación automática de la sala cuando la app manda su primer `sesion`.
2. Link estable por piloto, armado con el código de la sala.
3. Tabla de posiciones: posición, piloto, auto, vueltas, última y mejor vuelta, gap al líder, intervalo y estado (en pista, en boxes, desconectado).
4. Cabecera con pista, tipo de sesión y tiempo restante.
5. Indicador de frescura del dato y reconexión automática.
6. Orden por posición en vivo en carrera y por mejor vuelta en práctica y qualy.
7. Violeta para la mejor vuelta global y verde para la personal.
8. Con la sala inactiva, la página muestra “sala no activa, esperando datos”, reintenta sola y se llena cuando el piloto entra a una sesión.

**V2**

- Mapa de la pista con los autos y movimiento interpolado.
- Sectores violeta y verde. Antes hay que resolver de dónde salen los tiempos de sector de todos los autos (la API del juego, o los límites de sector sobre el spline medidos en el backend); el protocolo actual no los incluye.
- Detalle por piloto con gráfico de ritmo.
- Posiciones ganadas y perdidas, paradas en boxes y velocidad máxima.
- Aviso de “posible incidente”.
- Emisor de respaldo y filtro por clase.
- Seguir a un piloto con `?piloto=7`.
- Feed de eventos: nueva mejor vuelta, entradas a boxes.
- Exportar CSV o JSON antes de que cierre la sala.
- Modo pantalla completa o compacto, tema oscuro, QR y ES/EN.
- Entrada por la ruta principal sin link: sala recordada, coincidencia por IP, botón “Copiar link”, pantalla de inicio con la sección “Soy piloto” y campo de PIN (ver Entrada por la ruta principal).

## App de Python dentro de AC

La app lee a todos los autos con el módulo `ac` y manda los datos por UDP al backend; funciona sin acceso al servidor dedicado, con un solo piloto que la tenga instalada.

| Área | Qué hace |
| --- | --- |
| Lectura | Todos los autos: piloto, auto, posición, posición en vivo, vueltas, `spline`, coordenadas, velocidad, tiempo actual, última y mejor vuelta, boxes y conexión. También pista, layout y servidor. |
| Tipo de sesión | Lo lee de la memoria compartida `acpmf_graphics` y lo acepta solo cuando se confirma entre dos lecturas. Mientras tanto manda `-1`. |
| Envío | `timing` cada 0,5 s; `sesion` al cambiar el plantel o cada 5 s. Datagramas de hasta 1200 bytes, con `parte` y `partes` si no entran todos los autos. |
| Red | Socket UDP no bloqueante, DNS resuelto una sola vez, JSON armado con un codificador propio ASCII. Cuenta lo descartado si el envío falla. |
| Sala y link | Genera una clave aleatoria de 128 bits la primera vez y la guarda. Arma el link con el código de la sala y lo escribe en `link.txt`. |
| Conexión | Marca Conectado si recibió un `ack` en los últimos 5 s. |
| Ventana | Panel de 300x125 con estado, paquetes, acks, cantidad de autos, link y PIN de emparejamiento. |
| Configuración | `config.ini`: `host`, `port`, `send_interval`, `max_bytes`, `diagnostico`, `link_base` y `sala`. |
| Diagnóstico | Contadores de errores, envíos y descartes, y volcado periódico de la API y de los autos con `diagnostico=1`. Un error en un tick se registra y no tumba el juego. |
| Compatibilidad | Python 3.3 de AC: sin f-strings ni librerías externas, con `_socket.pyd` x64 en `stdlib64/`. |
| Distribución | Zip con `apps/python/LiveTiming/` para Content Manager, sin una clave de sala fija. |
| Pruebas | Listener UDP falso, ejecución con un `ac` simulado y verificador de sintaxis para Python 3.3. Los tres pasaron, y la app ya se probó dentro del juego real. Lo único sin probar es el PIN: se decidió después y todavía no está en la app. |

**Mejoras pendientes de la app**

1. Reintentar abrir el socket si falla el DNS o la red al arrancar; hoy se intenta una sola vez.
2. Guardar la clave en un archivo aparte de `config.ini`, para que un zip de reinstalación no la pise.
3. Validar que los acks vengan del backend y tengan el formato esperado.
4. Entregar con `diagnostico=0` y el host real.
5. Alargar el código del link a 16 caracteres, y leer el campo pin del ack para mostrarlo en la ventana del juego.

## Protocolo UDP

Cada datagrama es un objeto JSON ASCII de hasta 1200 bytes, sin conexión ni garantía de entrega.

**Campos comunes**

| Campo | Significado |
| --- | --- |
| `t` | Tipo de paquete: `sesion`, `timing` o `ack` |
| `sala` | Clave de la sala, 128 bits en hexadecimal |
| `emisor` | Id aleatorio generado en cada arranque de la app |
| `seq` | Contador que sube de a 1 por datagrama |
| `parte`, `partes` | Cuando el paquete se parte: parte actual (desde 0) y total. Cada parte lleva su propio `seq` y los campos de cabecera compartidos |

**Paquetes**

| Paquete | Contenido | Frecuencia |
| --- | --- | --- |
| `sesion` | `pista`, `layout`, `tipo`, `servidor` y `autos` con `i`, `piloto`, `auto`, `equipo` | Al cambiar algo o cada 5 s |
| `timing` | `ts` (ms desde que arrancó la app) y `autos` con `i`, `pos`, `posVivo`, `vueltas`, `spline`, `x`, `z`, `vel`, `actual`, `ultima`, `mejor`, `boxes`, `conectado` | Cada 0,5 s |
| `ack` | `{"t":"ack","seq":N}`, del backend a la app, con el campo pin | A paquetes válidos, como mucho uno cada 1 o 2 s por emisor |

**Convenciones**

- `null` es dato no disponible; los tiempos van en ms y 0 significa sin dato.
- `vueltas` son las vueltas completadas. `pos` solo cambia al cruzar la línea; `posVivo` es el orden en vivo.
- `tipo`: -1 desconocido, 0 práctica, 1 qualy, 2 carrera, 3 hotlap, 4 time attack, 5 drift, 6 drag. Los tipos 3 a 6 quedan fuera de alcance.
- Con 20 autos, `sesion` ocupa 2 datagramas y `timing` 4 por envío: unos 8 datagramas por segundo y 7 KB/s.
- El link público usa solo los primeros caracteres de la clave (el código); la clave completa nunca sale del backend.

## Reglas del backend

El backend Spring Boot recibe los datagramas, mantiene una sala en memoria por cada clave y publica una foto inmutable de cada sala cada 250 a 500 ms.

| Pieza | Regla |
| --- | --- |
| Receptor UDP | Escucha en el puerto 9600 con un buffer de unos 2 KB. Descarta lo que no empieza como JSON y limita paquetes por IP antes de parsear. Exige `t`, `sala`, `emisor` y `seq`. Responde `ack` solo a paquetes válidos. |
| Salas | Se crean solo con un `sesion` válido de una clave desconocida, hasta un máximo de salas. Un `timing` con clave desconocida se ignora. Un único hilo escritor modifica el estado. |
| Índices | Por clave completa (lo usa el receptor) y por código (lo usan los espectadores). La clave completa nunca se expone ni se escribe entera en el log. |
| Partes | Cada parte se aplica apenas llega, sin esperar a las demás. Cada auto guarda el `ts` de su última actualización y se descarta solo lo más viejo. Se tolera un desorden chico dentro del mismo `ts`. |
| Plantel | Cada parte de `sesion` hace un upsert por `i`. Un piloto se borra solo después de una ronda completa de `sesion`. |
| Reinicio de sala | Cuando cambian la pista, el layout o el servidor, o cuando `tipo` cambia entre dos valores válidos. Pasar de -1 a un tipo real no reinicia. |
| Clasificador | Carrera por `posVivo`; práctica y qualy por `mejor` mayor que 0. Se ocultan los slots con `conectado=false` o sin piloto. |
| Vueltas | Una vuelta se registra cuando `vueltas` sube y `ultima` cambia a un valor mayor que 0, en cualquier orden. Se evita duplicar por (auto, número de vuelta). Un salto de más de una vuelta deja la intermedia sin tiempo. Si `vueltas` baja, se reinicia el historial de ese auto. |
| Gaps | Solo en carrera. La pista se divide en unos 100 mini-sectores sobre `spline`. Se guarda el instante de cruce de cada uno, interpolado con el `ts` de la app, y el gap es el tiempo en que el de atrás llega al punto donde pasó el de adelante. Los doblados muestran “+1 vuelta”. |
| Publicación | Foto inmutable `EstadoSala` por STOMP en `/topic/sala/{código}` y por REST en `GET /api/salas/{código}/estado`. Un auto sin actualizar hace más de 1,5 s se marca como dato viejo. |
| Limpieza | Se borran las salas sin datos tras unos 2 minutos. El endpoint público limita pedidos por IP. |
| PIN de emparejamiento | Asigna a cada sala un PIN de 6 dígitos, único entre las salas activas, y se lo entrega a la app en el ack. Cambia cuando la sala se recrea. Resuelve el PIN a su sala con un límite de intentos por IP (propuesta: 5 por minuto) y registra los fallidos. |
| Espectadores | Hasta 3 conexiones simultáneas por sala, para tolerar dos pestañas o una reconexión antes de que se cierre la anterior. |
| IP del emisor | Guarda por sala la IP pública de origen del emisor, solo para la coincidencia por IP de la ruta principal. Nunca se expone. |
| Sala inactiva | Un código sin sala responde “sala no activa, esperando datos”, no un error. La página reintenta sola hasta que la sala reaparece. |

La app no manda si una vuelta fue válida, así que una vuelta anulada aparece con su tiempo como cualquier otra.

## Entrada por la ruta principal

Quien abre la ruta principal sin código es llevado a su sala si el sistema puede reconocerlo; si no, ve una pantalla de inicio. Es una función de V1 o V2, no del MVP.

**Orden de resolución**

1. **El navegador recuerda la última sala.** Se guarda en el navegador, sin login. Si hay una, redirige.
2. **Coincidencia por IP.** El backend guarda, por sala, la IP pública de origen del emisor (nunca se muestra). Si la IP de quien abre la página coincide con una sola sala, redirige a esa sala; si coincide con varias, muestra una lista corta para elegir.
3. **Pantalla de inicio.** Explica qué es el sitio y tiene una sección “Soy piloto” con los pasos de instalación y la descarga del zip de la app. El único campo es el PIN de emparejamiento, pensado como último recurso; quien tiene sala cae directamente en ella.

**Limitaciones**

- Solo sirve para el piloto. El ingeniero está en otra red y entra por el link.
- Con datos móviles, VPN o proxy la IP cambia y no hay coincidencia.
- En una red compartida (LAN party, cibercafé, proveedor con IP compartida) pueden aparecer salas ajenas; por eso se muestra una lista en vez de redirigir a ciegas.
- Si el juego sale por IPv4 y el navegador por IPv6, o al revés, no coinciden.
- Detrás de Caddy o nginx, el backend debe leer la IP real del cliente desde el encabezado del proxy.

**PIN de emparejamiento**

El PIN es el último recurso para entrar a la sala desde un dispositivo nuevo, sin link, sin sala recordada y sin coincidencia de IP.

- El backend asigna a cada sala un PIN de 6 dígitos, único entre las salas activas, y se lo entrega a la app dentro del ack. La app lo muestra en su ventana.
- En la pantalla de inicio, quien escribe el PIN correcto cae en la sala y el navegador la recuerda. También sirve para que el piloto le dicte el PIN al ingeniero.
- El PIN dura mientras la sala está activa y cambia si la sala se recrea.
- Los intentos se limitan por IP (propuesta: 5 por minuto) y se registran los fallidos.
- El PIN da el mismo acceso de solo lectura que el link y no permite enviar datos.

## Requisitos no funcionales y despliegue

El objetivo es menos de 1 s de latencia entre la pista y el navegador, sobre un solo VPS.

| Tema | Requisito |
| --- | --- |
| Latencia | Menos de 1 s de la pista al navegador. |
| Carga | Unos 7 KB/s y 8 datagramas por segundo por sala de 20 autos; 100 salas son unos 800 datagramas por segundo, trivial para un solo hilo. Con uso gratuito y hasta 3 espectadores por sala, el tráfico hacia los navegadores es chico. |
| Robustez | Perder un paquete retrasa unos pocos autos por medio segundo y no bloquea al resto. Si el backend cae, la app pasa a “Sin conexión” y la sala se recrea con el siguiente `sesion` (máximo 5 s). |
| Red | VPS con IP pública y UDP 9600 abierto. Un PaaS que solo expone HTTP no sirve. |
| HTTPS | Caddy o nginx delante, con `wss` para el WebSocket. |
| Diagnóstico | Contadores en el log: recibidos, inválidos, sala desconocida, descartados por `seq`, limitados por IP y rondas incompletas. |
| Seguridad | La clave viaja sin cifrar por UDP: quien capture el tráfico podría inyectar datos a esa sala. Es un riesgo aceptado por ahora. El endpoint público limita pedidos por IP y la clave completa nunca sale al navegador. |

## Fuera de alcance

El proyecto es solo live timing; esto queda afuera:

- Base de datos e historial de sesiones.
- Campeonatos y ligas.
- Cuentas, login y panel de admin.
- Telemetría propia.
- Overlay para OBS.
- Detección de colisiones y de límites de pista: las sanciones son manuales.
- Tipos de sesión 3 a 6 (hotlap, time attack, drift, drag).
- Plugin UDP del servidor dedicado como fuente de datos: la fuente es solo la app de Python.

## Decisiones&#32;

Quedan doce decisiones tomadas&#32;

**Decisiones tomadas**

1. **Código de sala de 16 caracteres** en vez de 8. Con 8 (32 bits), dos claves distintas pueden compartir código: el backend no crea la segunda sala y el link del segundo piloto mostraría la sala del primero, sin ningún error visible. Con 16 caracteres (64 bits) la colisión deja de ser realista.
2. **Tolerar desorden chico dentro del mismo `ts`**, con una guarda por auto, en vez de descartar estrictamente por `seq`.
3. **Entrada por la ruta principal:** el navegador recuerda la sala, luego coincidencia por IP, luego pantalla de inicio.
4. **Mejoras de la app de Python:** reintento del socket, clave en archivo aparte, validación del origen de los acks y entrega con `diagnostico=0` y host real.
5. **Dos pilotos en la misma carrera: no unir salas.** Cada piloto tiene su sala y su link, y cada app ya ve a todos los autos. La unión con emisor principal y respaldo queda para V2.
6. **Copiar el link lo resuelve la web:** tras la redirección por IP, la página ofrece un botón “Copiar link”. Abrir el navegador desde la app con `os.startfile` queda como prueba opcional dentro del juego.
7. **Pantalla de inicio:** explica el sitio y tiene la sección “Soy piloto” con instalación y descarga. Quien tiene sala cae directamente en ella; no hay campo para pegar el código del link.
8. **El plugin UDP del servidor queda fuera del proyecto.** La fuente de datos es la app de Python.
9. **Uso inicial gratuito,** con una sala por piloto pensada para un espectador: su ingeniero.
10. **Hasta 3 espectadores simultáneos por sala.** Un límite estricto de 1 bloquearía al ingeniero si abre dos pestañas o se reconecta antes de que se cierre la conexión anterior.
11. **PIN de emparejamiento** como salida para un dispositivo nuevo sin link ni sala recordada: 6 dígitos asignados por el backend y entregados a la app en el ack, que los muestra en su ventana. Es el único campo de la pantalla de inicio. El PIN cambia cada vez que la sala se recrea; el link es el que se mantiene.
12. **Reinicio de sala también por cambio de servidor.** Si el piloto salta a otro servidor con la misma pista y el mismo tipo en menos de 2 minutos, los historiales de vueltas y gaps de las dos carreras no se mezclan.

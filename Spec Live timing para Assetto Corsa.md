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
2. Entra a una sesión. La app genera una clave aleatoria la primera vez y la guarda, así que el link es siempre el mismo mientras no se borre esa clave. El backend crea la sala con el primer `sesion` que acepta.
3. Una ventana en el juego muestra Conectado o Sin conexión, paquetes enviados, acks, cantidad de autos y el link. El link también queda en `link.txt`.
4. Comparte el link con el ingeniero. No hace nada más durante la carrera.

**Qué ve quien abre el link**

- Con la sala activa: cabecera con pista, tipo de sesión y estado de la sala, y la tabla de posiciones que se actualiza dos veces por segundo.
- Sin sala: “sala no activa, esperando datos”, no un error.
- Los estados de la sala (activa, sin datos, finalizada) se definen en «Reglas del backend».

## Arquitectura

*Diagram: Los datos viajan en un solo sentido, de AC al navegador (arquitectura · 3 bloques, datos en un sentido)*

App de Python en AC · Lee todos los autos · Manda cada 0,5 s · Muestra Conectado\
Backend Spring Boot en VPS\
Receptor UDP :9600\
Salas en memoria\
Publica STOMP y REST\
Navegador (Angular) · Solo lectura · Se abre con un link · Tabla en vivo\
UDP\
ack\
WebSocket\
REST

La app manda UDP al backend, que guarda las salas en memoria y publica a los navegadores por WebSocket y REST; el ack de vuelta le permite a la app mostrar Conectado.

## Funcionalidades de la web

El MVP cubre la tabla en vivo de una sala; el mapa, el detalle por piloto y las extras quedan para V2.

**MVP**

1. Creación automática de la sala cuando el backend acepta el primer `sesion` de una clave nueva.
2. Link estable por piloto, armado con el código de la sala (16 caracteres).
3. Tabla de posiciones: posición, piloto, auto, vueltas, última y mejor vuelta, gap al líder, intervalo y estado (en pista, en boxes, desconectado). Los desconectados se muestran atenuados al final de la tabla.
4. Cabecera con pista, tipo de sesión y estado de la sala. El tiempo restante queda para V2.
5. Indicador de frescura: la página muestra el estado de la sala (activa, sin datos hace N s, finalizada) y reconecta sola. Un auto sin actualizar hace más de 1,5 s se marca como dato viejo.
6. Orden por posición en vivo en carrera y por mejor vuelta en práctica y qualy.
7. Colores: violeta para la mejor vuelta global de la sala y verde para la mejor personal (la `ultima` de un piloto cuando coincide con su `mejor`). Además del color, la celda lleva un marcador, para no depender solo del color.
8. Con la sala inactiva, la página muestra “sala no activa, esperando datos”, reintenta sola y se llena cuando el piloto entra a una sesión.
9. Formatos: tiempos `m:ss.mmm`, gaps con un decimal (`+1.2`), dato no disponible `—`. Interfaz en español, con diseño que se adapta al celular. Navegadores: las dos últimas versiones de Chrome, Edge, Firefox y Safari.

**V2**

- Tiempo restante y vueltas totales en la cabecera. Requiere campos nuevos en el protocolo y en la app de Python, que hoy no los leen.
- Bandera a cuadros y resultado final: al terminar la carrera, el orden y los gaps quedan fijos, y quien ya llegó conserva su puesto aunque se desconecte. Antes hay que probar en AC cómo se detecta la llegada de cada auto; puede requerir campos nuevos en el protocolo.
- Resultado de la sesión anterior: si el servidor pasa a otra sesión, el último resultado sigue disponible en memoria mientras exista la sala.
- PIN de emparejamiento, en el ack y en la pantalla de inicio (ver Entrada por la ruta principal).
- Mapa de la pista con los autos y movimiento interpolado.
- Barra de posición en pista, con cada auto según su `spline`: una vista más simple que el mapa, que no necesita el trazado.
- Sectores violeta y verde. Antes hay que resolver de dónde salen los tiempos de sector de todos los autos (la API del juego, o los límites de sector sobre el spline medidos en el backend); el protocolo actual no los incluye.
- Detalle por piloto con la lista de vueltas y un gráfico de ritmo.
- Columna de ritmo en la tabla: promedio de las últimas 5 vueltas.
- Posiciones ganadas y perdidas, paradas en boxes y velocidad máxima. Las paradas incluyen la cantidad, el tiempo en boxes y las vueltas desde la última.
- Aviso de “posible incidente”.
- Emisor de respaldo y filtro por clase.
- Seguir a un piloto con `?piloto=7`: resalta su fila y muestra si se acerca o se aleja del de adelante y del de atrás.
- Feed de eventos: nueva mejor vuelta, entradas a boxes, cambios de posición y desconexiones.
- Exportar CSV o JSON antes de que cierre la sala.
- Modo pantalla completa o compacto, tema oscuro, QR y ES/EN.
- Entrada por la ruta principal sin link: sala recordada, coincidencia por IP, botón “Copiar link”, pantalla de inicio con la sección “Soy piloto” y campo de PIN.

## App de Python dentro de AC

La app lee a todos los autos con el módulo `ac` y manda los datos por UDP al backend; funciona sin acceso al servidor dedicado, con un solo piloto que la tenga instalada.

| Área | Qué hace |
| --- | --- |
| Lectura | Todos los autos: piloto, auto, posición, posición en vivo, vueltas, `spline`, coordenadas, velocidad, tiempo actual, última y mejor vuelta, boxes y conexión. También pista, layout y servidor. |
| Tipo de sesión | Lo lee de la memoria compartida `acpmf_graphics` y lo acepta solo cuando se confirma entre dos lecturas. Mientras tanto manda `-1`. |
| Envío | `timing` cada 0,5 s; `sesion` al cambiar el plantel o cada 5 s. Datagramas de hasta 1200 bytes, con `parte` y `partes` si no entran todos los autos. |
| Red | Socket UDP no bloqueante. El DNS se resuelve al abrir el socket y, una vez que se logra, no se repite. JSON armado con un codificador propio ASCII. Cuenta lo descartado si el envío falla. |
| Sala y link | Genera una clave aleatoria de 128 bits la primera vez y la guarda en `%APPDATA%\LiveTiming\sala.txt`, fuera de la carpeta de la app. Arma el link con el código de la sala y lo escribe en `link.txt`. |
| Conexión | Marca Conectado si recibió un `ack` en los últimos 5 s. Un paquete que el backend rechaza (límites, tipo no soportado, código duplicado) no recibe ack: el piloto ve Sin conexión con el motivo «esperando ack». |
| Ventana | Panel con estado, paquetes, acks y cantidad de autos, y el link completo en su propia línea. |
| Configuración | `config.ini`: `host`, `port`, `send_interval`, `max_bytes`, `diagnostico` y `link_base`. La clave de la sala no va en `config.ini`. |
| Diagnóstico | Contadores de errores, envíos y descartes, y volcado periódico de la API y de los autos con `diagnostico=1`. Un error en un tick se registra y no tumba el juego. |
| Compatibilidad | Python 3.3 de AC: sin f-strings ni librerías externas, con `_socket.pyd` x64 en `stdlib64/`. |
| Distribución | Zip con `apps/python/LiveTiming/` para Content Manager, armado solo con los archivos versionados: sin clave de sala ni `link.txt`. |
| Pruebas | Listener UDP falso, ejecución con un `ac` simulado y verificador de sintaxis para Python 3.3. Los tres pasaron, y la app ya se probó dentro del juego real. |

**Mejoras pendientes de la app**

1. Reintentar abrir el socket si falla al arrancar. Es falla cualquier error al resolver el host, crear el socket o enlazarlo. Se reintenta dentro del tick, sin hilos, a los 5, 10, 20 y 40 s del fallo anterior; si el cuarto reintento falla, no se intenta más hasta la próxima sesión. La ventana muestra «no resuelve el host», «red no disponible» o «falta _socket.pyd» (este último no se reintenta) y el detalle va al log, que anota la primera falla, los cambios de causa y el éxito. La resolución DNS bloquea: se acepta que el juego pueda trabarse en esos intentos, al arrancar la sesión. Una caída de red o un cambio de IP del backend después de abrir el socket quedan fuera: se reinicia la sesión.
2. Guardar la clave en `%APPDATA%\LiveTiming\sala.txt` (una línea), para que ni una reinstalación ni un zip la pisen o la copien. Si el archivo no existe y `config.ini` tiene una clave válida en `sala=`, se copia y, solo si la copia se escribió, se vacía `sala=`; después manda `sala.txt`. Al leer se toleran BOM y espacios. Si el archivo no se puede leer, no se pisa. Si no se puede leer o escribir, se usa una clave de esta sesión y la ventana avisa «link temporal».
3. Validar los acks. Vale solo el que llega de la IP y el puerto a los que la app envía, es un objeto JSON con `t` igual a `ack` y `seq` entero, y ese `seq` ya se envió bien y es mayor que el del último ack aceptado. Los campos extra se ignoran. Cualquier otro se descarta, se cuenta y se loguea el primero y cada 500, con el motivo. Un datagrama de más de 2048 bytes se descarta y se sigue leyendo, hasta 64 por tick. El backend tiene que responder desde la misma IP a la que la app envía.
4. Entregar con `diagnostico=0` y el host real.
5. Alargar el código del link a 16 caracteres. El link se ve completo en la ventana, en su propia línea. Si `link_base` está vacío se usa el valor por defecto, y si no termina en `/`, se agrega.
6. Validar la clave de sala al arrancar: si no tiene exactamente 32 caracteres `0-9a-f` en minúscula (por ejemplo, porque falló `os.urandom` y se usó el respaldo de `aleatorio_hex`, o porque se cargó a mano), generar una nueva y avisarlo en el log. Si no, el backend la rechaza siempre y el piloto ve «Sin conexión» sin saber por qué.

En V2 la app además lee el campo `pin` del ack y lo muestra en la ventana.

## Protocolo UDP

Cada datagrama es un objeto JSON ASCII de hasta 1200 bytes (el `max_bytes` de la app), sin conexión ni garantía de entrega.

**Campos comunes**

| Campo | Significado |
| --- | --- |
| `t` | Tipo de paquete: `sesion`, `timing` o `ack` |
| `sala` | Clave de la sala, 128 bits en hexadecimal (32 caracteres) |
| `emisor` | Id aleatorio generado en cada arranque de la app: 8 caracteres hexadecimales en minúscula |
| `seq` | Contador que arranca en 1 y sube de a 1 por datagrama |
| `parte`, `partes` | Solo cuando el paquete se parte en 2 o más datagramas: parte actual (desde 0) y total. Cada parte lleva su propio `seq` (consecutivo dentro del mismo envío) y los campos de cabecera compartidos |

**Paquetes**

| Paquete | Contenido | Frecuencia |
| --- | --- | --- |
| `sesion` | `pista`, `layout`, `tipo`, `servidor` y `autos` con `i`, `piloto`, `auto`, `equipo` | Al cambiar algo o cada 5 s |
| `timing` | `ts` (ms desde que arrancó la app) y `autos` con `i`, `pos`, `posVivo`, `vueltas`, `spline`, `x`, `z`, `vel`, `actual`, `ultima`, `mejor`, `boxes`, `conectado` | Cada 0,5 s |
| `ack` | `{"t":"ack","seq":N}`, del backend a la app. En V2 suma `pin`, el PIN de 6 dígitos de la sala. | A paquetes aceptados, como mucho uno por segundo por emisor |

**Convenciones**

- `null` es dato no disponible; los tiempos van en ms y 0 significa sin dato.
- `vueltas` son las vueltas completadas. `pos` solo cambia al cruzar la línea; `posVivo` es el orden en vivo.
- `tipo`: -1 desconocido, 0 práctica, 1 qualy, 2 carrera, 3 hotlap, 4 time attack, 5 drift, 6 drag. Los tipos 3 a 6 quedan fuera de alcance.
- `servidor`: texto tal como lo informa el juego (nombre o `ip:puerto`); vacío si la sesión no es de un servidor.
- Con 20 autos, `sesion` ocupa 2 datagramas y `timing` 4 por envío: unos 8 datagramas por segundo y 7 KB/s.
- El link público usa solo los primeros 16 caracteres de la clave (el código); la clave completa nunca sale del backend.
- Rangos válidos: `i` de 0 a 63; `spline` de 0 a 1; `vel`, `vueltas` y los tiempos mayores o iguales a 0 (o `null`); `piloto`, `auto`, `equipo`, `pista` y `layout` hasta 64 caracteres, y `servidor` hasta 256. Un auto con un campo fuera de rango se descarta, no el paquete entero.

**Validación en el backend**

Lo que no cumple estas reglas se descarta y se cuenta. Nunca se corrige ni se completa (C7).

- **Datagrama.** Se procesa solo si su primer byte es `{`, sin espacios ni BOM antes, y si mide menos de 2048 bytes. Uno de 2048 bytes llenó el buffer y se considera truncado. Se aceptan los que superan 1200 bytes, por si la app tiene un `max_bytes` mayor. El JSON tiene que ser válido, sin texto después del objeto y sin claves repetidas. Los campos desconocidos se ignoran.
- **Cabecera.** Si falla, se descarta el paquete entero y se cuenta como inválido.
  - `t`: `sesion` o `timing`. `ack` o cualquier otro valor es inválido.
  - `sala`: exactamente 32 caracteres `0-9a-f`, en minúscula.
  - `emisor`: exactamente 8 caracteres `0-9a-f`, en minúscula.
  - `seq`: entero de 1 a 2^63 − 1.
  - `parte` y `partes`: vienen las dos o ninguna. `partes` va de 2 a 64 y `parte` de 0 a `partes − 1`.
  - `sesion`: `pista` y `layout` son texto de hasta 64 caracteres o `null`; `servidor`, de hasta 256 o `null` (los servidores online usan nombres largos). `tipo` es un entero; el rango -1 a 6 lo controla la regla «Tipos no soportados», no el parser. `autos` es un arreglo.
  - `timing`: `ts` es un entero mayor o igual a 0 y `autos` es un arreglo.
  - Un campo de cabecera ausente, o con otro tipo de dato, hace inválido el paquete.
- **Autos.** Si falla, se descarta solo ese auto y se cuenta en `autos_descartados`.
  - `i` es obligatorio: un entero de 0 a 63, nunca `null`.
  - Los demás campos pueden faltar o venir en `null`, y ambas cosas significan «sin dato». Si vienen, deben cumplir esto:
    - `piloto`, `auto` y `equipo`: texto de hasta 64 caracteres.
    - `pos`, `posVivo` y `vueltas`: enteros mayores o iguales a 0.
    - `actual`, `ultima` y `mejor`: enteros mayores o iguales a 0.
    - `spline`: número de 0 a 1.
    - `vel`: número mayor o igual a 0.
    - `x` y `z`: cualquier número.
    - `boxes` y `conectado`: booleanos.
  - «Entero» quiere decir un número JSON sin parte decimal ni exponente: `3.0` no cuenta como entero.
  - Si un `i` se repite dentro del mismo paquete, se conserva el primero y se descartan los siguientes.
  - Si el paquete traía autos y se descartaron todos, se descarta el paquete entero como inválido, para que una parte vacía no borre pilotos. Un `autos: []` enviado así por la app es válido.
- **Textos.** El largo se cuenta en caracteres, después de decodificar los escapes `\uXXXX`.

## Reglas del backend

El backend Spring Boot recibe los datagramas, mantiene una sala en memoria por cada clave y publica una foto inmutable de cada sala cada 250 ms (solo si hubo cambios).

| Pieza | Regla |
| --- | --- |
| Receptor UDP | Escucha en el puerto 9600 (configurable) con un buffer de 2048 bytes. Limita a 200 paquetes por segundo por IP antes de cualquier filtro, y cuenta todo lo que llega de esa IP. Después descarta lo que no empieza con `{`. Una vez parseado, limita a 60 paquetes por segundo por emisor, con el par (`sala`, `emisor`) como clave, porque varios pilotos pueden compartir la IP pública y una app con 64 autos manda unos 33 datagramas en el segundo del latido de `sesion`. Los límites usan una ventana fija de 1 s: en el borde entre dos ventanas pueden pasar hasta el doble, y eso se acepta. Valida cabecera y autos según «Validación en el backend». El propio limitador borra las claves vencidas cuando pasó 1 minuto desde la última limpieza. Si no puede abrir el puerto, el backend no arranca y lo dice en el log. Un error al procesar un datagrama se cuenta como inválido y el hilo sigue. Al cerrarse, el receptor cierra el socket y escribe el resumen de contadores en el log. |
| Acks | Un componente aparte solo envía acks: el hilo escritor le pide uno después de aceptar un paquete. Un `sesion` se acepta cuando se aplica a una sala, nueva o existente, y un `timing` cuando actualiza al menos un auto. Todo lo demás se rechaza, no recibe ack y se cuenta: límite de salas, tipo no soportado, código duplicado, emisor duplicado, `sesion` obsoleto, `timing` de una clave desconocida y `timing` sin ningún auto aplicable. Un paquete rechazado no cambia la hora del último paquete, el emisor activo ni la IP de la sala. El límite de un `ack` por segundo usa el par (`sala`, `emisor`). Un `ack` que no se puede enviar se loguea y se cuenta como `errores_ack`, sin reintento. |
| Salas | Se crean solo con un `sesion` válido de una clave desconocida, hasta 200 salas en total y 5 salas por IP del emisor. Para los dos límites cuentan todas las salas que existen, activas o no, y solo se controlan al crear: si una sala cambia de IP, no se borra. Un `sesion` rechazado por un límite se cuenta como `salas_rechazadas`, y un `timing` con clave desconocida se ignora y se cuenta como `sala_desconocida`. Un único hilo escritor modifica el estado y recibe todo por una sola cola de eventos de 10 000 lugares: paquetes y comandos internos, como la baja de una sala vencida. Con la cola al 80 % se descartan los `timing` y se cuentan como `timing_cola`; los `sesion` y los comandos internos nunca se descartan y, si la cola está llena, quien los encola espera. Una sala vive como máximo 12 horas desde que se creó (un reinicio no vuelve a contar). Se controla cuando llega un paquete de su clave: la sala vencida se borra y ese paquete se trata como de una clave desconocida, con los mismos límites. Lo mismo pasa con una sala que lleva 10 minutos o más sin paquetes aceptados y todavía no se borró. |
| Índices | Por clave completa (lo usa el hilo escritor) y por código (lo usa el hilo escritor para los duplicados; los espectadores leen por código el mapa de fotos). Son mapas concurrentes del JDK que solo escribe el hilo escritor. Los contadores de límites (por IP, por emisor, PIN, espectadores) son estructuras atómicas del JDK, hechas a mano y sin librerías. Las salas solo las modifica el hilo escritor. La clave completa nunca se expone ni se escribe entera en el log. |
| Código duplicado | Si llega un `sesion` con una clave nueva cuyo código (los primeros 16 caracteres) ya pertenece a otra sala, no se crea la sala, no hay ack y se cuenta como `codigo_duplicado`. Una sala finalizada conserva su código hasta que se borra. |
| Emisor | Cada sala tiene un emisor activo. Si llega otro mientras el activo tuvo un paquete aceptado hace 5 s o menos, el nuevo se descarta y se cuenta como `emisor_duplicado`. Si el activo lleva más de 5 s sin paquetes aceptados, el primer paquete válido de otro emisor, sea `sesion` o `timing`, lo reemplaza: se borran los `ts` guardados de cada auto y los cruces de mini-sectores de los gaps, y se conserva el historial de vueltas. |
| Orden | `timing`: cada auto guarda el `ts` de su última actualización y se descarta, solo para ese auto, un `ts` menor (se cuenta como `timing_viejo`); con el mismo `ts` se aplica. `sesion`: las partes de un envío forman una ronda, identificada por el emisor y por `seq − parte` (un `sesion` sin partes es una ronda completa). Se descarta, y se cuenta como `sesion_obsoletos`, el de una ronda anterior a la última aplicada de ese emisor y la parte que ya se aplicó. Las partes de una misma ronda se aceptan en cualquier orden. |
| Partes | Cada parte se aplica apenas llega, sin esperar a las demás. En un `sesion` partido, la regla de reinicio y la de tipos no soportados se evalúan con la primera parte que llega de cada ronda, porque todas repiten la cabecera. |
| Plantel | Cada parte de `sesion` hace un upsert por `i`; si un `i` aparece en dos partes, vale la última aplicada. Una ronda completa es un envío del que llegaron todas las partes de 0 a `partes - 1`; la que queda incompleta cuando empieza otra se cuenta como `rondas_incompletas`. Un piloto se borra solo después de una ronda completa en la que ya no aparece. Si en un `i` aparece un `piloto` distinto del último nombre que tuvo, se reinicia el historial de ese auto (vueltas y cruces). Un nombre vacío o `null` no cuenta como cambio: si vuelve el mismo piloto, conserva su historial. Un `timing` de un `i` que no está en el plantel se ignora y se cuenta como `auto_sin_plantel`. La sala guarda lo último que recibió: un `null` pisa el dato anterior y queda como «sin dato». Al cambiar el piloto también se descarta el último `timing` del auto, así la fila no muestra datos del anterior. |
| Reinicio de sala | Cuando cambian la pista, el layout, el servidor o el `tipo`. Se compara contra el último valor con dato, no contra el último recibido: en `tipo`, el último 0, 1 o 2; en `servidor`, el último no vacío; en `pista` y `layout`, el último distinto de `null`. Así, práctica → -1 → qualy reinicia, y pasar por primera vez de -1 a un tipo o de servidor vacío a un servidor no reinicia. Reiniciar borra plantel, historial de vueltas y cruces de gaps; conserva el código, la clave y a los espectadores conectados, que reciben la nueva foto sin desconectarse. |
| Tipos no soportados | Un `sesion` con `tipo` 3 a 6, o fuera de -1 a 6, se rechaza sin ack y se cuenta como `tipo_no_soportado`. Con una clave desconocida no crea sala. Si la sala existe y el paquete pasa las reglas de emisor y de orden, la sala deja de aplicar sus `timing` (se cuentan como `tipo_no_soportado`) hasta que se acepte un `sesion` de tipo soportado: conserva la última foto y envejece como una sala sin paquetes. |
| Clasificador | Devuelve las filas visibles en orden, cada una con su posición (1 a n, sin huecos), el nombre a mostrar y el estado. **Visibilidad:** se oculta el auto sin piloto (`null` o vacío), salvo que esté desconectado y haya tenido nombre: se muestra con el último. **Tipo:** manda el último confirmado (0, 1 o 2), aunque el último recibido sea -1; -1 solo vale si nunca hubo uno. **Orden:** primero los conectados y al final los de `conectado=false`, cada grupo con el mismo criterio. En carrera y con -1, por `posVivo` mayor que 0, de menor a mayor. En práctica y qualy, por `mejor` mayor que 0, de menor a mayor. Los que no tienen el dato (`null`, 0 o ningún `timing`) van después, por `i`. **Empates:** en carrera y con -1, por `i`; en práctica y qualy gana quien marcó antes, según la hora del backend en que llegó ese `mejor`, y si coincide, por `i`. Esa hora se guarda cuando llega un `mejor` mayor que 0 distinto del último mayor que 0; un `null` o un 0 no la borran, un cambio de piloto sí. **Estado:** `desconectado` si `conectado=false` (`null` cuenta como conectado); si no, `boxes` si `boxes=true`; si no, `en_pista`. |
| Vueltas | Se evalúa con cada `timing` aplicado al auto y con el reloj del backend. **Referencias:** cada auto recuerda el último `vueltas` contado y la última `ultima` mayor que 0; `null` es sin dato y no cambia ninguna, y un `ultima` 0 tampoco. **Línea base:** la fija el primer `timing` del auto con `vueltas` con dato, sin registrar vuelta; desde ahí, cualquier `ultima` mayor que 0 distinta de la referencia es un cambio, aunque sea la primera. Un auto nuevo en el plantel o un cambio de piloto (RB-09) empiezan de cero: sin historial, referencias ni nada pendiente. **Vuelta:** cuando `vueltas` supera la referencia se abre la vuelta con ese número, y su `ts` es el de ese `timing`. `ultima` cambió si llega un valor mayor que 0 distinto de su referencia. Si el cambio llega en el mismo `timing` o después, la vuelta se registra con ese tiempo, aunque hayan pasado más de 2 s. Si llegó antes, sirve solo si la subida llega 2 s después como máximo; si no, se descarta. Si cambia varias veces, vale la última. Cada cambio se usa para una sola vuelta. **Sin tiempo:** si un `timing` llega 2 s o más después de la subida y `ultima` sigue sin cambiar (incluso si es 0 o `null`), la vuelta se registra con tiempo `null`; nunca se repite el anterior. También queda sin tiempo una vuelta pendiente cuando `vueltas` vuelve a subir. Si el auto no manda más `timing`, la pendiente no se registra. **Saltos:** si `vueltas` sube más de 1, todas las intermedias se registran sin tiempo, y la última sigue la regla normal. Vale también para las vueltas perdidas en un silencio o un reemplazo de emisor. **Bajas:** un `vueltas` menor que la referencia no registra nada ni cambia las referencias. Si el siguiente `vueltas` con dato de ese auto también es menor (aunque no sea igual) y llega con otro `ts`, se borran el historial, los cruces y lo pendiente, y ese `timing` pasa a ser la línea base; si no, la baja se ignora. Un `vueltas` menor con el mismo `ts` que el de la baja es un datagrama repetido: no confirma ni descarta. Rige igual después de reemplazar al emisor. Por eso un número de vuelta nunca se registra dos veces. Se guardan hasta 200 vueltas por auto, contando las que no tienen tiempo; al pasarse se borra la más vieja. El `ts` solo es comparable entre vueltas del mismo emisor; el orden lo da el número. La columna Última y la Mejor usan los valores `ultima` y `mejor` del juego; el historial no los reemplaza. |
| Gaps | **Distancia:** `vueltas + spline`. **Cruces:** la pista se divide en 100 mini-sectores con bordes en `k/100` de `spline`. Con cada `timing` aplicado al auto, cada borde avanzado entre la muestra anterior y la actual es un cruce: su instante se interpola linealmente con el `ts` de la app y se guarda con su número de vuelta. Por borde se guardan el último cruce y el de la vuelta anterior. Solo se registra un borde posterior, por vuelta y borde, al último registrado, así que un retroceso (marcha atrás, trompo) y repasar después lo recorrido no registran nada. Tampoco registra un avance de más de 0,1 de vuelta entre dos muestras (teletransporte a boxes o hueco largo); se sigue desde la muestra nueva. La excepción es un salto de entre 0,9 y 1,1 vueltas, en cualquier sentido, que no es real (retroceso sobre la línea, o `vueltas` y `spline` que no cambiaron juntos): esa muestra se ignora y se sigue desde la anterior. Un `spline` 1.0 todavía no cruzó la línea y cuenta como 0,9999. Una muestra con `spline` o `vueltas` en `null` y una baja aislada de `vueltas` (RB-13) se ignoran. La muestra anterior y el último registrado se borran junto con los cruces (RB-06, RB-09, RB-10 y RB-13). **Carrera:** el líder es la primera fila del clasificador (RB-12) y «el de adelante», la fila anterior. El gap al líder es el tiempo entre que el líder y el auto cruzaron, en la misma vuelta, el último borde que cruzó el auto; el intervalo es lo mismo contra la fila anterior. Van en ms y solo cambian al cruzar un borde o al cambiar el orden, así que un auto detenido conserva el último. No hay gap, intervalo ni doblado hasta que el auto y su referencia tengan `vueltas` de 1 o más. **Doblados:** si la distancia del líder menos la del auto es 1 o más, `vueltasDoblado` es la parte entera (“+N vueltas”) y `gapLider` es `null`. El intervalo de un auto a 1 vuelta o más de la fila anterior es `null`. Sin doblado, `vueltasDoblado` es `null`. **Sin dato (`null`):** el gap y el intervalo del líder, los de un desconectado, un resultado negativo y cuando falta el cruce de alguno de los dos en ese borde y vuelta. **Práctica y qualy:** gap e intervalo son la diferencia de `mejor` con la primera fila y con la anterior; son `null` para la primera fila, para un desconectado, si falta alguno de los dos `mejor` o si el resultado es negativo, y `vueltasDoblado` es siempre `null`. Mientras no haya un tipo confirmado (-1), no hay gaps, intervalos ni doblados. |
| Publicación | Foto inmutable `EstadoSala` por STOMP en `/topic/sala/{código}` y por REST en `GET /api/salas/{código}/estado`; el contrato está en «Contrato hacia el navegador». Cada 250 ms el backend arma la foto de cada sala y actualiza la que lee REST. Por STOMP la publica solo si difiere de la última publicada, sin contar `sinDatosMs`, y además cada 1 s mientras la sala está `sin_datos`. Si una sala ya no existe, por el motivo que sea, publica `inactiva` una vez y borra su foto. El WebSocket está en `/ws`, sin SockJS y solo para el mismo origen. Detrás del proxy con TLS el backend ve `http`, así que el origen público se declara en `livetiming.origen-publico` (por ejemplo, `https://dominio`); sin proxy se deja vacío. Los mensajes que entran por el WebSocket se procesan con un solo hilo, en el orden en que llegan: con varios, una desconexión puede adelantarse a su suscripción y dejarla registrada para siempre. Un cliente no puede enviar mensajes y solo puede suscribirse a `/topic/sala/` seguido de 16 caracteres `0-9a-f`, sin comodines. Un error al publicar se loguea y se cuenta como `errores_publicacion`, sin reintento y sin cortar el hilo. Un auto es dato viejo si lleva más de 1,5 s sin actualizar o si nunca recibió un `timing`. |
| Estados de la sala | `activa`: último paquete aceptado hace menos de 3 s. `sin_datos`: desde 3 s y menos de 2 minutos sin paquetes (pausa, menú o app muda); la página muestra la última foto con el aviso. `finalizada`: desde 2 y menos de 10 minutos sin paquetes; la última foto queda visible y marcada como finalizada, y es el resultado final que ve el ingeniero. A los 10 minutos la sala se borra. Cualquier paquete aceptado la devuelve a `activa` sin reiniciarla, salvo que cambien pista, layout, tipo o servidor. |
| Limpieza | Las salas se borran a los 10 minutos sin paquetes. `GET /api/salas/{código}/estado` limita a 60 pedidos por minuto por IP, con una ventana fija por minuto de reloj (en el borde entre dos pueden pasar hasta el doble, y se acepta). Cuentan todos los pedidos a esa ruta, también los que responden 400 o `inactiva`; no cuentan otras rutas ni `/ws`. El pedido que sobra recibe 429 sin cuerpo ni `Retry-After` y se cuenta como `limitados_rest`. La página conserva lo que muestra y reintenta a su ritmo normal. Varias pestañas detrás de la misma IP comparten el cupo, y se acepta. |
| Espectadores | Hasta 3 conexiones STOMP simultáneas por código, incluida la del piloto si mira la página. Cuentan por código, exista o no la sala: el lugar se conserva aunque la sala se borre, se recree o se reinicie. Cada conexión tiene una sola suscripción a la vez; otra mientras está activa, repetida o a otro código, se rechaza. El lugar se libera al cancelar la suscripción o al cerrarse la conexión. Cliente y servidor mandan heartbeats cada 10 s, y una conexión muerta libera su lugar en 40 s como máximo. El conteo es atómico: nunca hay más de 3. Las consultas REST no cuentan. La cuarta recibe una trama `ERROR` con la cabecera `message` igual a `sala_llena`, se cierra esa conexión y se cuenta como `espectadores_rechazados`; la página muestra “sala llena” sin tabla y vuelve a intentar cada 10 s. Los envíos y suscripciones no permitidos se cuentan como `suscripciones_rechazadas`. No hay tope de conexiones WebSocket por IP: es un riesgo aceptado. |
| IP del emisor | Guarda por sala la IP del último paquete aceptado, para el límite de salas por IP y, en V2, para la coincidencia por IP de la ruta principal. El receptor entrega cada paquete junto con su dirección de origen. Nunca se expone y se borra con la sala. |
| IP del navegador | Detrás de Caddy o nginx, en el mismo servidor, se toma de `X-Forwarded-For`, y solo si la conexión llega desde el proxy local (loopback, `127.0.0.0/8` o `::1`). Se usa el último valor del último encabezado, que es el que agrega el proxy; lo anterior lo puede inventar el cliente. Si falta, está vacío o no es una IP, se usa la dirección de la conexión. La IP se compara en su forma canónica. Que un cliente IPv6 rote direcciones para esquivar el límite es un riesgo aceptado. |
| Sala inactiva | Un código sin sala responde “sala no activa, esperando datos”, no un error. |
| Ritmo (V2) | Cada vuelta del historial guarda si fue **con boxes**: el auto se informó con `boxes=true` al menos una vez mientras la recorría. El `timing` en el que sube `vueltas` ya es de la vuelta siguiente, así que un pit lane que cruza la línea marca la de entrada y la de salida. Sin dato de boxes, la vuelta es sin boxes; las salteadas de un salto van sin marca. La **mediana de referencia** es la de los tiempos de las vueltas con tiempo y sin boxes (con una cantidad par, el promedio de las dos del medio). **Cuenta** la vuelta con tiempo, sin boxes y que no supera el 107 % de la mediana sin redondear (el 107 % exacto cuenta). El **ritmo** es el promedio, redondeado al ms, de las últimas 5 que cuentan, o de las que haya; sin ninguna, `null`. No tiene límite de antigüedad. Se recalcula cuando cambia el historial: una vuelta nueva, una vieja borrada por el tope o un borrado. |
| Vueltas hacia el navegador (V2) | `GET /api/salas/{código}/vueltas` entrega las vueltas guardadas de los autos que tienen historial y nombre (si el actual está vacío, el último que tuvo), desconectados incluidos. La copia la arma el hilo escritor cada 250 ms y REST solo la lee; no se publica por STOMP. Responde como `/estado` (inactiva, 400 y 429), con su propio límite de 60 pedidos por minuto por IP, para que no deje sin pedidos a la tabla; los rechazados suman `limitados_rest`. |
| Datos de carrera (V2) | **Largada:** solo en carrera, se revisa cada 250 ms con los conectados con piloto. Todos con 0 vueltas y menos de 5 km/h: en la grilla (también al volver a largar; ahí se borran los datos de abajo). Desde la grilla, el primero que supera 30 km/h la da por vista. Si al empezar a recibir ya había vueltas o alguien a más de 30, no se vio. **Referencia:** la posición de cada auto mientras todos están detenidos en la grilla; sin largada vista, la primera. Ganadas es referencia menos posición; un desconectado no tiene. **Paradas:** cada paso de pista a boxes después de la largada; el tiempo va desde ahí hasta volver a la pista, con el `ts` de la app, y queda sin dato si el auto se desconecta, pasan 3 s o más sin datos suyos o cambia el emisor. **Velocidad máxima:** la mayor recibida, en cualquier sesión. **Posible incidente:** en carrera ya largada, conectado, fuera de boxes y a menos de 30 km/h durante 3 s; se quita al llegar a 30, entrar a boxes o desconectarse; un dato faltante o un hueco de más de 1,5 s reinicia la cuenta. Todo se borra con un reinicio, y lo de un auto, con un cambio de piloto o una baja de vueltas confirmada (RB-13). El detalle está en la [spec de la rama 14](Docs/ramas/14-datos-carrera/spec.md). |

La app no manda si una vuelta fue válida, así que una vuelta anulada aparece con su tiempo como cualquier otra.

## Contrato hacia el navegador

La página usa REST para la foto inicial y para reintentar mientras la sala no existe, y STOMP para las actualizaciones. Al reconectarse repite el pedido REST y vuelve a suscribirse. Con la sala inactiva reintenta cada 3 s, y de a 10 s después de un minuto.

- `GET /api/salas/{código}/estado` responde 200 con `{"estado":"inactiva"}`, sin ningún otro campo, si no hay sala; por STOMP va lo mismo. Responde 400 si el código no tiene 16 caracteres `0-9a-f` en minúscula y 429 si se supera el límite por IP.
- `EstadoSala` (REST y STOMP): `codigo`, `estado` (`activa`, `sin_datos`, `finalizada` o `inactiva`), `sinDatosMs`, `pista`, `layout`, `tipo` y `autos`.
- Cada auto: `i`, `posicion`, `piloto`, `auto`, `vueltas`, `ultima`, `mejor`, `gapLider`, `intervalo` (en ms, o `null`), `vueltasDoblado`, `estado` (`en_pista`, `boxes` o `desconectado`), `viejo`, `mejorGlobal` y `mejorPersonal`. Los tiempos van en ms y `null` es sin dato; la página los formatea. `posicion` es el lugar en la tabla (1 a n) y `piloto` el nombre a mostrar, los dos según el clasificador.
- `sinDatosMs` es `null` en `activa`; en `sin_datos` y `finalizada`, los ms desde el último paquete aceptado.
- `tipo` es el último confirmado (-1 si nunca hubo uno); `pista` y `layout`, los últimos con dato.
- Un `ultima` o `mejor` 0 del juego sale como `null`; `vueltas` 0 queda en 0.
- `mejorGlobal` marca la celda Mejor de las filas visibles cuyo `mejor` es el menor, desconectados incluidos; con empate, todas.
- `mejorPersonal` marca la celda Última si `ultima` y `mejor` tienen dato y son iguales. Puede convivir con `mejorGlobal`.
- El nombre del piloto y del auto se muestran siempre como texto, nunca como HTML.
- `EstadoSala` no incluye la clave de la sala, el PIN ni la IP del emisor.
- (V2) `EstadoSala` suma `reinicios`, cuántas veces se borró el plantel, y cada auto suma `ritmo` (ms o `null`) y `versionVueltas`, que cambia con cada cambio de su historial.
- (V2) `/vueltas` responde `{"codigo","pista","layout","tipo","autos":[{"i","piloto","auto","version","mediana","vueltas":[{"numero","tiempo","boxes","cuenta"}]}]}`. `version` es la `versionVueltas` del auto, `mediana` la de referencia (ms redondeados o `null`) y un `tiempo` sin dato va `null`.
- (V2) `EstadoSala` suma `largadaVista` (boolean) y cada auto suma `cambioPosicion` (ganadas; negativo, perdidas), `paradas`, `boxesMs`, `vueltasDesdeParada`, `velocidadMaxima` (km/h, entero), `incidente` (boolean) y `spline`. Fuera de carrera, `cambioPosicion`, `paradas`, `boxesMs` y `vueltasDesdeParada` van en `null`, `incidente` y `largadaVista` en `false`.

**Comportamiento de la página**

- **Ruta.** La página de una sala es `/s/{código}`, con 16 caracteres `0-9a-f` en minúscula. Cualquier otra URL, incluida la raíz, y un 400 del REST muestran «link inválido», sin más pedidos.
- **Arranque.** Primero pide REST. Se suscribe por STOMP solo si la sala existe. Si pasa a `inactiva`, cierra la conexión (libera su lugar) y vuelve a consultar por REST.
- **Reintentos.** Con la sala inactiva o la conexión caída reintenta cada 3 s y, pasado un minuto, cada 10 s, sin rendirse. El minuto arranca al entrar en ese estado y se reinicia al salir.
- **Refresco.** Con la sala abierta, además de STOMP, pide REST cada 10 s, porque suscribirse no envía la foto. Descarta una respuesta REST si llegó un mensaje STOMP después de hacer el pedido.
- **Sin conexión.** Ante un corte, un error 5xx o falta de red muestra «sin conexión, reintentando». Si ya había tabla, la conserva atenuada.
- **429.** Conserva lo que muestra y reintenta a su ritmo normal. Si es la primera carga, muestra «cargando». Varias pestañas detrás de la misma IP comparten el cupo.
- **Heartbeats y segundo plano.** Los heartbeats de 10 s salen de un Web Worker, para que una pestaña oculta no los frene. Al volver a la pestaña, pide REST y reconecta si hace falta.
- **Sala llena.** Apaga la reconexión automática, muestra «sala llena» sin tabla y reintenta cada 10 s sin sacar el mensaje. El servidor no confirma la suscripción: se da por aceptada si llega una foto o pasan 2 s sin `ERROR`. Tras un corte, la propia página puede verlo hasta 40 s, y se acepta.

**Pantalla**

- **Celular.** En menos de 600 px cada auto ocupa dos líneas, con todos los datos. A 360 px no hay scroll horizontal.
- **Navegadores.** Se prueban a mano Chrome y Edge. Firefox y Safari quedan anotados como no verificados.
- **Marcas.** Violeta con `◆` y verde con `▲`, con contraste mínimo de 4,5:1.
- **Dato viejo.** En una sala `activa`, la fila `viejo` va en gris y cursiva. En `sin_datos` y `finalizada` no se marca fila por fila.
- **Textos.** Tipo: «Práctica», «Qualy», «Carrera» y `—` para -1. Autos: «En pista», «Boxes» y «Desconectado». `pista` `null` o vacía es `—`; un `layout` vacío se omite. Con la sala abierta y `autos` vacío: «sin pilotos todavía».
- **Sin datos.** «sin datos hace N s», con N en segundos enteros hacia abajo, siempre en segundos. `finalizada` no muestra N.
- **Formatos.** Gaps con un decimal y siempre en segundos (`+83.4`); 0 ms es `+0.0`. «+1 vuelta» o «+N vueltas» va en la columna Gap. El gap del líder es `—`. Los minutos de un tiempo crecen (`12:03.456`). `vueltas` `null` es `—`.
- **Nombres.** Los largos se cortan con `…`. El nombre del auto se muestra tal como llega.
- **Seguir a un piloto (V2).** Se sigue desde el panel del piloto y queda en `?piloto=N`, donde N es su lugar (`i`); un valor no válido se ignora. Si en ese lugar aparece otro nombre, se deja de seguir y se avisa. La fila lleva `★` y un borde. En carrera, arriba de la tabla van los vecinos con su intervalo y la tendencia, una vez por vuelta.
- **Feed de eventos (V2).** Mejor vuelta (de la sala y personal), entrada a boxes, cambio de posición que dura 3 s y desconexión, desde que se abrió la página. Se abre con «Eventos», en el lugar del panel. Lo que cambió durante un corte o un silencio no se anota, y un reinicio de sala o la sala inactiva lo vacían. El detalle de las dos funciones está en la [spec de la rama 13](Docs/ramas/13-seguir-piloto/spec.md).
- **Datos de carrera (V2).** En carrera, `↑N` o `↓N` junto a la posición, «⚠ posible incidente» en la columna Estado y, arriba de la tabla, una barra que es la vuelta con los autos en pista según su `spline`. El panel del piloto muestra paradas, última en boxes, vueltas desde la última (con una aclaración si no se vio la largada) y la velocidad máxima.
- **Ritmo, detalle y descarga (V2).** La tabla suma la columna «Ritmo» y se adapta al ancho que tiene disponible. Tocar una fila abre un panel con las vueltas del piloto, su mediana de referencia y un gráfico comparable con otro piloto; desde 1000 px va al costado y por debajo ocupa la pantalla. Las vueltas guardadas se descargan en CSV o JSON mientras la sala exista. El detalle está en la [spec de la rama 12](Docs/ramas/12-vueltas-y-ritmo/spec.md).

## Entrada por la ruta principal

Quien abre la ruta principal sin código es llevado a su sala si el sistema puede reconocerlo; si no, ve una pantalla de inicio. Es una función de V2, no del MVP.

**Orden de resolución**

1. **El navegador recuerda la última sala.** Se guarda en el navegador, sin login. Si hay una y está activa o sin datos, redirige.
2. **Coincidencia por IP.** El backend guarda, por sala, la IP de origen del emisor (nunca se muestra). Entre las salas activas o sin datos, si la IP de quien abre la página coincide con una sola, redirige a esa sala, con un aviso y sin recordarla; si coincide con varias, muestra una lista corta para elegir, con piloto, pista, tipo de sesión y cantidad de autos. En IPv6 se compara el prefijo /64.
3. **Sala recordada finalizada o inactiva.** Si no hubo coincidencia, redirige igual a la recordada, que espera los datos.
4. **Pantalla de inicio.** Está en `/inicio`, que nunca redirige, y toda sala tiene un enlace para ir. Explica qué es el sitio y tiene una sección “Soy piloto” con los pasos de instalación y la descarga del zip de la app. El único campo es el PIN de emparejamiento, pensado como último recurso; quien tiene sala cae directamente en ella.

**Limitaciones**

- La coincidencia por IP solo sirve para el piloto. El ingeniero está en otra red y entra por el link.
- Con datos móviles, VPN o proxy la IP cambia y no hay coincidencia.
- En una red compartida (LAN party, cibercafé, proveedor con IP compartida) pueden aparecer salas ajenas; por eso se muestra una lista en vez de redirigir a ciegas.
- Si el juego sale por IPv4 y el navegador por IPv6, o al revés, no coinciden.

El detalle está en la [spec de la rama 16](Docs/ramas/16-entrada-sin-link/spec.md).

**PIN de emparejamiento (V2)**

El PIN es el último recurso para entrar a la sala desde un dispositivo nuevo, sin link, sin sala recordada y sin coincidencia de IP.

- El backend asigna a cada sala un PIN de 6 dígitos, único entre las salas activas, y se lo entrega a la app dentro del ack. La app lo muestra en su ventana.
- En la pantalla de inicio, quien escribe el PIN correcto cae en la sala y el navegador la recuerda. También sirve para que el piloto le dicte el PIN al ingeniero.
- El PIN dura mientras la sala existe y cambia si la sala se recrea (se borra y vuelve a crearse; un reinicio de sala no lo cambia).
- Los intentos se limitan a 5 por minuto por IP y a 50 por minuto en total; se registran los fallidos.
- El PIN da el mismo acceso de solo lectura que el link y no permite enviar datos.

## Requisitos no funcionales y despliegue

El objetivo es menos de 1 s de latencia entre la pista y el navegador, sobre un solo VPS.

| Tema | Requisito |
| --- | --- |
| Latencia | Menos de 1 s de la pista al navegador: hasta 0,5 s de envío de la app, 0,25 s de publicación del backend y el resto de red. Lo verificable en el backend: la foto se publica a más tardar 250 ms después de aplicar un paquete. |
| Carga | Unos 7 KB/s y 8 datagramas por segundo por sala de 20 autos; 100 salas son unos 800 datagramas por segundo, trivial para un solo hilo. Con uso gratuito y hasta 3 espectadores por sala, el tráfico hacia los navegadores es chico. |
| Memoria | Hasta 64 autos por sala, 200 vueltas por auto y 100 mini-sectores con dos instantes por auto; con 200 salas es una carga chica. |
| Robustez | Perder un paquete retrasa unos pocos autos por medio segundo y no bloquea al resto. Si el backend cae o se reinicia, las salas se pierden: la app pasa a “Sin conexión”, la sala se recrea con el siguiente `sesion` (máximo 5 s), los navegadores reconectan solos y el historial de vueltas y gaps empieza de cero. No se despliega durante una sesión en vivo. |
| Red | VPS con IP pública y UDP 9600 abierto. Un PaaS que solo expone HTTP no sirve. |
| HTTPS | Caddy o nginx delante, con `wss` para el WebSocket. El mismo dominio sirve el frontend compilado como archivos estáticos y reenvía `/api` y `/ws` al backend, así que no hay CORS. |
| Versiones | Java 21, Spring Boot 4.x (la versión estable más nueva que ofrezca Spring Initializr), empaquetado como jar, y la versión LTS vigente de Angular. |
| Diagnóstico | Contadores en el log, con un resumen de nivel INFO cada 60 s: `recibidos`, `aceptados`, `invalidos`, `autos_descartados`, `sala_desconocida`, `sesion_obsoletos`, `timing_viejo`, `timing_cola`, `auto_sin_plantel`, `limitados_ip`, `limitados_emisor`, `salas_rechazadas`, `codigo_duplicado`, `emisor_duplicado`, `tipo_no_soportado`, `rondas_incompletas`, `errores_ack`, `errores_publicacion`, `errores_escritor` (un evento que falló en el hilo escritor), `limitados_rest`, `espectadores_rechazados`, `suscripciones_rechazadas` y, en V2, intentos de PIN fallidos. Los valores son acumulados desde el arranque. El primero sale a los 60 s y se imprime aunque no haya actividad. Lo escribe el `Tick`: una línea cuando pasaron 60 s o más desde la anterior, también si el reloj saltó varios minutos; si el hilo escritor se traba, no sale, y se acepta. Sin librerías de métricas. |
| Seguridad | La clave viaja sin cifrar por UDP: quien capture el tráfico podría inyectar datos a esa sala. Quien tiene el link conoce los primeros 16 caracteres de la clave (64 de 128 bits). Ambos son riesgos aceptados por ahora. La sala finalizada conserva su código 10 minutos, lo que limita que otro lo ocupe. El endpoint público limita pedidos por IP y la clave completa nunca sale al navegador. |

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

## Decisiones tomadas

Estas dieciséis decisiones están cerradas.

1. **Código de sala de 16 caracteres** en vez de 8. Con 8 (32 bits), dos claves distintas pueden compartir código: el backend no crea la segunda sala y el link del segundo piloto mostraría la sala del primero, sin ningún error visible. Con 16 caracteres (64 bits) la colisión deja de ser realista.
2. **Tolerar desorden chico dentro del mismo `ts`**, con una guarda por auto, en vez de descartar estrictamente por `seq`. El `seq` se usa para ordenar los `sesion`.
3. **Entrada por la ruta principal:** el navegador recuerda la sala, luego coincidencia por IP, luego pantalla de inicio. Si la sala recordada está finalizada o inactiva, va primero la coincidencia por IP. Es V2.
4. **Mejoras de la app de Python:** quedan en la lista de “Mejoras pendientes de la app”, que incluye el código de 16 caracteres.
5. **Dos pilotos en la misma carrera: no unir salas.** Cada piloto tiene su sala y su link, y cada app ya ve a todos los autos. La unión con emisor principal y respaldo queda para V2.
6. **Copiar el link lo resuelve la web** (V2): tras la redirección por IP, la página ofrece un botón “Copiar link”. Abrir el navegador desde la app con `os.startfile` queda como prueba opcional dentro del juego.
7. **Pantalla de inicio** (V2): explica el sitio y tiene la sección “Soy piloto” con instalación y descarga. Quien tiene sala cae directamente en ella; no hay campo para pegar el código del link.
8. **El plugin UDP del servidor queda fuera del proyecto.** La fuente de datos es la app de Python.
9. **Uso inicial gratuito,** con una sala por piloto pensada para un espectador: su ingeniero.
10. **Hasta 3 espectadores simultáneos por sala.** Un límite estricto de 1 bloquearía al ingeniero si abre dos pestañas o se reconecta antes de que se cierre la conexión anterior.
11. **El PIN de emparejamiento queda para V2.** El MVP no asigna PIN, el ack no lo lleva y la app no lo muestra. El link es el único acceso.
12. **Reinicio de sala también por cambio de servidor.** Los historiales de vueltas y gaps de dos carreras en servidores distintos no se mezclan, aunque coincidan la pista y el tipo.
13. **El tiempo restante queda para V2.** La cabecera del MVP muestra pista, tipo de sesión y estado de la sala; el protocolo y la app de Python no cambian.
14. **Los pilotos desconectados se muestran atenuados al final de la tabla,** con el estado “desconectado”, en vez de desaparecer.
15. **Al terminar la sesión la sala queda finalizada 10 minutos** con el último estado visible. El backend no sabe cuándo termina la sesión: se considera finalizada cuando pasan 2 minutos sin paquetes.
16. **Los valores de los límites quedan fijados** en las reglas del backend (200 paquetes por segundo por IP, 60 por emisor, 5 salas por IP, 200 salas, 60 pedidos por minuto por IP en REST), para poder probarlos.

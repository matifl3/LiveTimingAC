# Spec: Parser de paquetes y receptor UDP

**Rama:** `feature/parser-paquetes`  
**Depende de:** [01](../01-esqueleto-backend/)  
**Tareas:** T-09 a T-21  
**Cubre:** RF: — · otros: PU, RB-01, RNF-5, RNF-8 (contadores de esta rama), RNF-9, C6, C7, C9, C11  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Que el backend reciba datagramas por UDP, los valide contra el protocolo y los convierta en objetos tipados, con los límites por IP y por emisor.

## Entra en esta rama

- Datagramas de la app como fixtures (C6). Se capturan corriendo el `LiveTiming.py` real con el módulo `ac` falso (`tests/correr_app.py`): el codificador y la partición son los de la app, así que cuentan como datagramas reales. Si se capturan datagramas dentro del juego, se suman a los fixtures.
- `ParserPaquetes`, con todas las reglas de «Validación en el backend».
- `LimitadorVentana`, solo con la ventana fija de 1 s y la limpieza de claves vencidas.
- `ContadoresDiagnostico`, con los contadores de esta rama: `recibidos`, `invalidos`, `autos_descartados`, `limitados_ip` y `limitados_emisor`.
- `ReceptorUdp`, con puerto configurable (9600 por defecto), buffer de 2048 bytes, arranque, errores y cierre según RB-01. En esta rama el paquete parseado no va a ningún lado: la rama 03 lo conecta a la cola de eventos.

## No entra en esta rama

- Crear salas o aplicar paquetes: lo hace la rama 3.
- Acks: rama 7.
- La ventana de 1 minuto del limitador, el límite de pedidos REST y los espectadores: rama 8.
- El resumen de contadores cada 60 s: rama 8 (T-79). En esta rama el resumen se escribe solo al cerrar el receptor.
- El rango de `tipo` (-1 a 6): lo controla la regla «Tipos no soportados» en la rama 3.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Protocolo UDP (completo, porque el parser lo implementa)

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
- Rangos válidos: `i` de 0 a 63; `spline` de 0 a 1; `vel`, `vueltas` y los tiempos mayores o iguales a 0 (o `null`); `piloto`, `auto`, `equipo`, `pista`, `layout` y `servidor` hasta 64 caracteres. Un auto con un campo fuera de rango se descarta, no el paquete entero.

**Validación en el backend**

Lo que no cumple estas reglas se descarta y se cuenta. Nunca se corrige ni se completa (C7).

- **Datagrama.** Se procesa solo si su primer byte es `{`, sin espacios ni BOM antes, y si mide menos de 2048 bytes. Uno de 2048 bytes llenó el buffer y se considera truncado. Se aceptan los que superan 1200 bytes, por si la app tiene un `max_bytes` mayor. El JSON tiene que ser válido, sin texto después del objeto y sin claves repetidas. Los campos desconocidos se ignoran.
- **Cabecera.** Si falla, se descarta el paquete entero y se cuenta como inválido.
  - `t`: `sesion` o `timing`. `ack` o cualquier otro valor es inválido.
  - `sala`: exactamente 32 caracteres `0-9a-f`, en minúscula.
  - `emisor`: exactamente 8 caracteres `0-9a-f`, en minúscula.
  - `seq`: entero de 1 a 2^63 − 1.
  - `parte` y `partes`: vienen las dos o ninguna. `partes` va de 2 a 64 y `parte` de 0 a `partes − 1`.
  - `sesion`: `pista`, `layout` y `servidor` son texto de hasta 64 caracteres o `null`. `tipo` es un entero; el rango -1 a 6 lo controla la regla «Tipos no soportados», no el parser. `autos` es un arreglo.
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

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-01 | Receptor UDP | Escucha en el puerto 9600 (configurable) con un buffer de 2048 bytes. Limita a 200 paquetes por segundo por IP antes de cualquier filtro, y cuenta todo lo que llega de esa IP. Después descarta lo que no empieza con `{`. Una vez parseado, limita a 60 paquetes por segundo por emisor, con el par (`sala`, `emisor`) como clave, porque varios pilotos pueden compartir la IP pública y una app con 64 autos manda unos 33 datagramas en el segundo del latido de `sesion`. Los límites usan una ventana fija de 1 s: en el borde entre dos ventanas pueden pasar hasta el doble, y eso se acepta. Valida cabecera y autos según «Validación en el backend». El propio limitador borra las claves vencidas cuando pasó 1 minuto desde la última limpieza. Si no puede abrir el puerto, el backend no arranca y lo dice en el log. Un error al procesar un datagrama se cuenta como inválido y el hilo sigue. Al cerrarse, el receptor cierra el socket y escribe el resumen de contadores en el log. |

## Criterios de aceptación

- [x] Todas las tareas de `tasks.md` están tildadas (T-09 a T-21).
- [x] Pasa `cd backend && ./mvnw test`.
- [x] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9), y cada caso de descarte de «Validación en el backend» tiene el suyo (C7).
- [x] Ningún test abre el puerto 9600: los `@SpringBootTest` usan el puerto 0 (C11).
- [x] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [x] La rama entra a `developer` por pull request (C15).

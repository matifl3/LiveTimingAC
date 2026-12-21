# Spec: Parser de paquetes y receptor UDP

**Rama:** `feature/parser-paquetes`  
**Depende de:** [01](../01-esqueleto-backend/)  
**Tareas:** T-09 a T-21  
**Cubre:** RF: — · otros: PU, RB-01, RNF-5, C6, C7  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Que el backend reciba datagramas por UDP, los valide contra el protocolo y los convierta en objetos tipados, con los límites por IP y por emisor.

## Entra en esta rama

- Datagramas reales de la app como fixtures (C6).
- `ParserPaquetes` con validación de campos y rangos.
- `LimitadorVentana` (ventanas de 1 s y 1 min) y `ContadoresDiagnostico`.
- `ReceptorUdp` en el puerto 9600.

## No entra en esta rama

- Crear salas o aplicar paquetes: lo hace la rama 3.
- Acks: rama 7.
- Límite de pedidos REST y espectadores: rama 8.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Protocolo UDP (completo, porque el parser lo implementa)

Cada datagrama es un objeto JSON ASCII de hasta 1200 bytes, sin conexión ni garantía de entrega.

**Campos comunes**

| Campo | Significado |
| --- | --- |
| `t` | Tipo de paquete: `sesion`, `timing` o `ack` |
| `sala` | Clave de la sala, 128 bits en hexadecimal (32 caracteres) |
| `emisor` | Id aleatorio generado en cada arranque de la app |
| `seq` | Contador que sube de a 1 por datagrama |
| `parte`, `partes` | Cuando el paquete se parte: parte actual (desde 0) y total. Cada parte lleva su propio `seq` (consecutivo dentro del mismo envío) y los campos de cabecera compartidos |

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

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-01 | Receptor UDP | Escucha en el puerto 9600 con un buffer de 2048 bytes. Descarta lo que no empieza con `{` y limita a 100 paquetes por segundo por IP antes de parsear; una vez parseado, limita a 30 por segundo por emisor, porque varios pilotos pueden compartir la IP pública. Exige `t`, `sala`, `emisor` y `seq` con el formato y los rangos del protocolo. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-09 a T-21).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

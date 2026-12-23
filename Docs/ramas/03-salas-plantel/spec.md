# Spec: Salas, plantel y reglas de consistencia

**Rama:** `feature/salas-plantel`  
**Depende de:** [02](../02-parser-paquetes/)  
**Tareas:** T-22 a T-46  
**Cubre:** RF: RF-1 · otros: RB-02 (aceptado o rechazado), RB-03 a RB-11, RB-19, RNF-8 (contadores de esta rama), C5, C7, C8  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Que el hilo escritor cree y mantenga las salas en memoria aplicando las reglas de orden, partes, plantel, emisor, reinicio y tipos no soportados.

## Entra en esta rama

- Cola de eventos y hilo escritor.
- `RegistroSalas` con sus límites (200 salas, 5 por IP, 12 horas, código duplicado).
- `Sala` con cabecera, plantel y reglas de orden, partes, emisor y reinicio. Cada auto ya tiene las vueltas y los cruces como datos vacíos, que llenan las ramas 05 y 06.
- Rechazo de tipos 3 a 6 y guardado de la IP del emisor.
- Que el procesador informe si aceptó o rechazó cada paquete (lo usa la rama 7 para el ack).
- Los contadores de los descartes de esta rama y el de `aceptados`.

## No entra en esta rama

- Clasificación, vueltas y gaps: ramas 4, 5 y 6.
- Enviar acks, publicar fotos, programar el `Tick` y borrar salas a los 10 minutos: rama 7. Hasta entonces el límite de 200 salas no se libera, salvo por el tope de 12 horas, y se acepta porque el backend no se despliega antes.
- Espectadores y límites REST: rama 8.

## Funcionalidades del MVP que cubre

- **RF-1:** Creación automática de la sala cuando el backend acepta el primer `sesion` de una clave nueva.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-03 | Salas | Se crean solo con un `sesion` válido de una clave desconocida, hasta 200 salas en total y 5 salas por IP del emisor. Para los dos límites cuentan todas las salas que existen, activas o no, y solo se controlan al crear: si una sala cambia de IP, no se borra. Un `sesion` rechazado por un límite se cuenta como `salas_rechazadas`, y un `timing` con clave desconocida se ignora y se cuenta como `sala_desconocida`. Un único hilo escritor modifica el estado y recibe todo por una sola cola de eventos de 10 000 lugares: paquetes y comandos internos, como la baja de una sala vencida. Con la cola al 80 % se descartan los `timing` y se cuentan como `timing_cola`; los `sesion` y los comandos internos nunca se descartan y, si la cola está llena, quien los encola espera. Una sala vive como máximo 12 horas desde que se creó (un reinicio no vuelve a contar). Se controla cuando llega un paquete de su clave: la sala vencida se borra y ese paquete se trata como de una clave desconocida, con los mismos límites. Lo mismo pasa con una sala que lleva 10 minutos o más sin paquetes aceptados y todavía no se borró. |
| RB-04 | Índices | Por clave completa (lo usa el hilo escritor) y por código (lo usa el hilo escritor para los duplicados; los espectadores leen por código el mapa de fotos). Son mapas concurrentes del JDK que solo escribe el hilo escritor. Los contadores de límites (por IP, por emisor, PIN, espectadores) son estructuras atómicas del JDK, hechas a mano y sin librerías. Las salas solo las modifica el hilo escritor. La clave completa nunca se expone ni se escribe entera en el log. |
| RB-05 | Código duplicado | Si llega un `sesion` con una clave nueva cuyo código (los primeros 16 caracteres) ya pertenece a otra sala, no se crea la sala, no hay ack y se cuenta como `codigo_duplicado`. Una sala finalizada conserva su código hasta que se borra. |
| RB-06 | Emisor | Cada sala tiene un emisor activo. Si llega otro mientras el activo tuvo un paquete aceptado hace 5 s o menos, el nuevo se descarta y se cuenta como `emisor_duplicado`. Si el activo lleva más de 5 s sin paquetes aceptados, el primer paquete válido de otro emisor, sea `sesion` o `timing`, lo reemplaza: se borran los `ts` guardados de cada auto y los cruces de mini-sectores de los gaps, y se conserva el historial de vueltas. |
| RB-07 | Orden | `timing`: cada auto guarda el `ts` de su última actualización y se descarta, solo para ese auto, un `ts` menor (se cuenta como `timing_viejo`); con el mismo `ts` se aplica. `sesion`: las partes de un envío forman una ronda, identificada por el emisor y por `seq − parte` (un `sesion` sin partes es una ronda completa). Se descarta, y se cuenta como `sesion_obsoletos`, el de una ronda anterior a la última aplicada de ese emisor y la parte que ya se aplicó. Las partes de una misma ronda se aceptan en cualquier orden. |
| RB-08 | Partes | Cada parte se aplica apenas llega, sin esperar a las demás. En un `sesion` partido, la regla de reinicio y la de tipos no soportados se evalúan con la primera parte que llega de cada ronda, porque todas repiten la cabecera. |
| RB-09 | Plantel | Cada parte de `sesion` hace un upsert por `i`; si un `i` aparece en dos partes, vale la última aplicada. Una ronda completa es un envío del que llegaron todas las partes de 0 a `partes - 1`; la que queda incompleta cuando empieza otra se cuenta como `rondas_incompletas`. Un piloto se borra solo después de una ronda completa en la que ya no aparece. Si en un `i` aparece un `piloto` distinto del último nombre que tuvo, se reinicia el historial de ese auto (vueltas y cruces). Un nombre vacío o `null` no cuenta como cambio: si vuelve el mismo piloto, conserva su historial. Un `timing` de un `i` que no está en el plantel se ignora y se cuenta como `auto_sin_plantel`. La sala guarda lo último que recibió: un `null` pisa el dato anterior y queda como «sin dato». Al cambiar el piloto también se descarta el último `timing` del auto, así la fila no muestra datos del anterior. |
| RB-10 | Reinicio de sala | Cuando cambian la pista, el layout, el servidor o el `tipo`. Se compara contra el último valor con dato, no contra el último recibido: en `tipo`, el último 0, 1 o 2; en `servidor`, el último no vacío; en `pista` y `layout`, el último distinto de `null`. Así, práctica → -1 → qualy reinicia, y pasar por primera vez de -1 a un tipo o de servidor vacío a un servidor no reinicia. Reiniciar borra plantel, historial de vueltas y cruces de gaps; conserva el código, la clave y a los espectadores conectados, que reciben la nueva foto sin desconectarse. |
| RB-11 | Tipos no soportados | Un `sesion` con `tipo` 3 a 6, o fuera de -1 a 6, se rechaza sin ack y se cuenta como `tipo_no_soportado`. Con una clave desconocida no crea sala. Si la sala existe y el paquete pasa las reglas de emisor y de orden, la sala deja de aplicar sus `timing` (se cuentan como `tipo_no_soportado`) hasta que se acepte un `sesion` de tipo soportado: conserva la última foto y envejece como una sala sin paquetes. |
| RB-19 | IP del emisor | Guarda por sala la IP del último paquete aceptado, para el límite de salas por IP y, en V2, para la coincidencia por IP de la ruta principal. El receptor entrega cada paquete junto con su dirección de origen. Nunca se expone y se borra con la sala. |

### Del ack, solo el resultado aceptado o rechazado

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-02 | Acks | Un componente aparte solo envía acks: el hilo escritor le pide uno después de aceptar un paquete. Un `sesion` se acepta cuando se aplica a una sala, nueva o existente, y un `timing` cuando actualiza al menos un auto. Todo lo demás se rechaza, no recibe ack y se cuenta: límite de salas, tipo no soportado, código duplicado, emisor duplicado, `sesion` obsoleto, `timing` de una clave desconocida y `timing` sin ningún auto aplicable. Un paquete rechazado no cambia la hora del último paquete, el emisor activo ni la IP de la sala. El límite de un `ack` por segundo usa el par (`sala`, `emisor`). Un `ack` que no se puede enviar se loguea y se cuenta como `errores_ack`, sin reintento. |

## Criterios de aceptación

- [x] Todas las tareas de `tasks.md` están tildadas (T-22 a T-46).
- [x] Pasa `cd backend && ./mvnw test`.
- [x] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [x] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [x] La rama entra a `developer` por pull request (C15).

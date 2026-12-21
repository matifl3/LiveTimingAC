# Spec: Salas, plantel y reglas de consistencia

**Rama:** `feature/salas-plantel`  
**Depende de:** [02](../02-parser-paquetes/)  
**Tareas:** T-22 a T-46  
**Cubre:** RF: RF-1 · otros: RB-03 a RB-11, RB-19, C5, C7, C8  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Que el hilo escritor cree y mantenga las salas en memoria aplicando las reglas de orden, partes, plantel, emisor, reinicio y tipos no soportados.

## Entra en esta rama

- Cola de eventos y hilo escritor.
- `RegistroSalas` con sus límites (200 salas, 5 por IP, 12 horas, código duplicado).
- `Sala` con cabecera, plantel y reglas de orden, partes, emisor y reinicio.
- Rechazo de tipos 3 a 6 y guardado de la IP del emisor.
- Que el procesador informe si aceptó o rechazó cada paquete (lo usa la rama 7 para el ack).

## No entra en esta rama

- Clasificación, vueltas y gaps: ramas 4, 5 y 6.
- Enviar acks y publicar fotos: rama 7.
- Espectadores y límites REST: rama 8.

## Funcionalidades del MVP que cubre

- **RF-1:** Creación automática de la sala cuando el backend acepta el primer `sesion` de una clave nueva.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-03 | Salas | Se crean solo con un `sesion` válido de una clave desconocida, hasta 200 salas en total y 5 salas activas por IP del emisor. Un `timing` con clave desconocida se ignora. Un único hilo escritor modifica el estado y recibe todo por una sola cola de eventos de 10 000 lugares: paquetes y comandos internos, como la baja de una sala vencida. Con la cola al 80 % se descartan los `timing`; los `sesion` y los comandos internos siguen entrando y nunca se descartan. Una sala vive como máximo 12 horas seguidas; después se cierra y se recrea con el siguiente `sesion`. |
| RB-04 | Índices | Por clave completa (lo usa el hilo escritor) y por código (lo leen los espectadores, a través del mapa de fotos). Son mapas concurrentes del JDK que solo escribe el hilo escritor. Los contadores de límites (por IP, por emisor, PIN, espectadores) son estructuras atómicas del JDK, hechas a mano y sin librerías. Las salas solo las modifica el hilo escritor. La clave completa nunca se expone ni se escribe entera en el log. |
| RB-05 | Código duplicado | Si llega un `sesion` con una clave nueva cuyo código (los primeros 16 caracteres) ya pertenece a otra sala, no se crea la sala, no hay ack y se cuenta como `codigo_duplicado`. Una sala finalizada conserva su código hasta que se borra. |
| RB-06 | Emisor | Cada sala tiene un emisor activo. Si llega otro mientras el activo envió en los últimos 5 s, el nuevo se descarta y se cuenta como `emisor_duplicado`. Si el activo lleva más de 5 s callado, el nuevo lo reemplaza: se borran los `ts` guardados de cada auto y los cruces de mini-sectores de los gaps, y se conserva el historial de vueltas. |
| RB-07 | Orden | `timing`: cada auto guarda el `ts` de su última actualización y se descarta lo más viejo; se tolera un desorden chico dentro del mismo `ts`. `sesion`: se descarta si su `seq` es menor o igual al del último `sesion` aplicado del mismo emisor. |
| RB-08 | Partes | Cada parte se aplica apenas llega, sin esperar a las demás. En un `sesion` partido, la regla de reinicio se evalúa con la parte 0 de la ronda; las demás repiten la cabecera y no cuentan para eso. |
| RB-09 | Plantel | Cada parte de `sesion` hace un upsert por `i`. Una ronda completa es un envío del que llegaron todas las partes de 0 a `partes - 1`. Un piloto se borra solo después de una ronda completa en la que ya no aparece. Si el `piloto` de un `i` cambia, se reinicia el historial de ese auto (vueltas y cruces). Un `timing` de un `i` que no está en el plantel se ignora. |
| RB-10 | Reinicio de sala | Cuando cambian la pista, el layout o el servidor, o cuando `tipo` cambia entre dos valores válidos. Pasar de -1 a un tipo real, o de servidor vacío a un servidor, no reinicia. Reiniciar borra plantel, historial de vueltas y cruces de gaps; conserva el código, la clave y a los espectadores conectados, que reciben la nueva foto sin desconectarse. |
| RB-11 | Tipos no soportados | Un paquete con `tipo` 3 a 6, o fuera de -1 a 6, se rechaza sin ack y se cuenta como `tipo_no_soportado`. |
| RB-19 | IP del emisor | Guarda por sala la IP del último paquete aceptado, para el límite de salas por IP y, en V2, para la coincidencia por IP de la ruta principal. Nunca se expone y se borra con la sala. |

### Del ack, solo el resultado aceptado o rechazado

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-02 | Acks | Un componente aparte solo envía acks: el hilo escritor le pide uno después de aceptar un paquete. Un paquete válido pero rechazado (límite de salas, tipo no soportado, código duplicado, `timing` de una clave desconocida) no recibe ack y se cuenta. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-22 a T-46).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

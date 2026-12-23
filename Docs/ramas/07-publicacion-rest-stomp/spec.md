# Spec: Publicación por REST y STOMP, y acks

**Rama:** `feature/publicacion-rest-stomp`  
**Depende de:** [03](../03-salas-plantel/), [04](../04-clasificador/), [05](../05-vueltas/), [06](../06-gaps-carrera/)  
**Tareas:** T-62 a T-74  
**Cubre:** RF: RF-4, RF-5, RF-7, RF-8 · otros: RB-02, RB-15, RB-16, RB-17 (borrado), RB-21, RC, RNF-1, PU (ack)  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Publicar la foto inmutable de cada sala por REST y STOMP, calcular los estados de la sala y responder los acks.

## Entra en esta rama

- `EstadoSala` y `AutoEstado` como `record`.
- Estados `activa`, `sin_datos`, `finalizada` e `inactiva`, y borrado a los 10 minutos.
- `Tick` que publica solo lo que cambió.
- `GET /api/salas/{código}/estado` con 200 y 400.
- `EmisorAcks`.
- Cálculo de `mejorGlobal` y `mejorPersonal`.
- WebSocket en `/ws` y el interceptor que rechaza envíos de clientes y suscripciones que no sean a un código exacto.
- Llamada a `CalculadorGaps.calcular` (rama 06) para llevar gap, intervalo y doblados en la foto.

## No entra en esta rama

- Límite de pedidos REST y espectadores: rama 8.
- La pantalla: rama 9.

## Funcionalidades del MVP que cubre

- **RF-4 (parcial: los datos de la cabecera):** Cabecera con pista, tipo de sesión y estado de la sala. El tiempo restante queda para V2.
- **RF-5 (parcial: estado de la sala y dato viejo):** Indicador de frescura: la página muestra el estado de la sala (activa, sin datos hace N s, finalizada) y reconecta sola. Un auto sin actualizar hace más de 1,5 s se marca como dato viejo.
- **RF-7 (parcial: `mejorGlobal` y `mejorPersonal`):** Colores: violeta para la mejor vuelta global de la sala y verde para la mejor personal (la `ultima` de un piloto cuando coincide con su `mejor`). Además del color, la celda lleva un marcador, para no depender solo del color.
- **RF-8 (parcial: la respuesta `inactiva`):** Con la sala inactiva, la página muestra “sala no activa, esperando datos”, reintenta sola y se llena cuando el piloto entra a una sesión.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-02 | Acks | Un componente aparte solo envía acks: el hilo escritor le pide uno después de aceptar un paquete. Un `sesion` se acepta cuando se aplica a una sala, nueva o existente, y un `timing` cuando actualiza al menos un auto. Todo lo demás se rechaza, no recibe ack y se cuenta: límite de salas, tipo no soportado, código duplicado, emisor duplicado, `sesion` obsoleto, `timing` de una clave desconocida y `timing` sin ningún auto aplicable. Un paquete rechazado no cambia la hora del último paquete, el emisor activo ni la IP de la sala. El límite de un `ack` por segundo usa el par (`sala`, `emisor`). Un `ack` que no se puede enviar se loguea y se cuenta como `errores_ack`, sin reintento. |
| RB-15 | Publicación | Foto inmutable `EstadoSala` por STOMP en `/topic/sala/{código}` y por REST en `GET /api/salas/{código}/estado`; el contrato está en «Contrato hacia el navegador». Cada 250 ms el backend arma la foto de cada sala y actualiza la que lee REST. Por STOMP la publica solo si difiere de la última publicada, sin contar `sinDatosMs`, y además cada 1 s mientras la sala está `sin_datos`. Si una sala ya no existe, por el motivo que sea, publica `inactiva` una vez y borra su foto. El WebSocket está en `/ws`, sin SockJS y solo para el mismo origen. Detrás del proxy con TLS el backend ve `http`, así que el origen público se declara en `livetiming.origen-publico` (por ejemplo, `https://dominio`); sin proxy se deja vacío. Un cliente no puede enviar mensajes y solo puede suscribirse a `/topic/sala/` seguido de 16 caracteres `0-9a-f`, sin comodines. Un error al publicar se loguea y se cuenta como `errores_publicacion`, sin reintento y sin cortar el hilo. Un auto es dato viejo si lleva más de 1,5 s sin actualizar o si nunca recibió un `timing`. |
| RB-16 | Estados de la sala | `activa`: último paquete aceptado hace menos de 3 s. `sin_datos`: desde 3 s y menos de 2 minutos sin paquetes (pausa, menú o app muda); la página muestra la última foto con el aviso. `finalizada`: desde 2 y menos de 10 minutos sin paquetes; la última foto queda visible y marcada como finalizada, y es el resultado final que ve el ingeniero. A los 10 minutos la sala se borra. Cualquier paquete aceptado la devuelve a `activa` sin reiniciarla, salvo que cambien pista, layout, tipo o servidor. |
| RB-17 | Limpieza | Las salas se borran a los 10 minutos sin paquetes. El endpoint público limita a 60 pedidos por minuto por IP. |
| RB-21 | Sala inactiva | Un código sin sala responde “sala no activa, esperando datos”, no un error. |

### Contrato hacia el navegador

La página usa REST para la foto inicial y para reintentar mientras la sala no existe, y STOMP para las actualizaciones. Al reconectarse repite el pedido REST y vuelve a suscribirse. Con la sala inactiva reintenta cada 3 s, y de a 10 s después de un minuto.

- `GET /api/salas/{código}/estado` responde 200 con `{"estado":"inactiva"}`, sin ningún otro campo, si no hay sala; por STOMP va lo mismo. Responde 400 si el código no tiene 16 caracteres `0-9a-f` en minúscula y 429 si se supera el límite por IP.
- `EstadoSala` (REST y STOMP): `codigo`, `estado` (`activa`, `sin_datos`, `finalizada` o `inactiva`), `sinDatosMs`, `pista`, `layout`, `tipo` y `autos`.
- Cada auto: `i`, `posicion`, `piloto`, `auto`, `vueltas`, `ultima`, `mejor`, `gapLider`, `intervalo` (en ms, o `null`), `vueltasDoblado`, `estado` (`en_pista`, `boxes` o `desconectado`), `viejo`, `mejorGlobal` y `mejorPersonal`. Los tiempos van en ms y `null` es sin dato; la página los formatea.
- `sinDatosMs` es `null` en `activa`; en `sin_datos` y `finalizada`, los ms desde el último paquete aceptado.
- `tipo` es el último confirmado (-1 si nunca hubo uno); `pista` y `layout`, los últimos con dato.
- Un `ultima` o `mejor` 0 del juego sale como `null`; `vueltas` 0 queda en 0.
- `mejorGlobal` marca la celda Mejor de las filas visibles cuyo `mejor` es el menor, desconectados incluidos; con empate, todas.
- `mejorPersonal` marca la celda Última si `ultima` y `mejor` tienen dato y son iguales. Puede convivir con `mejorGlobal`.
- El nombre del piloto y del auto se muestran siempre como texto, nunca como HTML.
- `EstadoSala` no incluye la clave de la sala, el PIN ni la IP del emisor.

## Límites aceptados

- Una foto puede salir a mitad de una ronda: tras un reinicio se ve media grilla, o se mezclan datos de dos envíos. Se completa en el `Tick` siguiente.
- La app todavía arma el link con 8 caracteres y el endpoint exige 16: ese link da 400 hasta la rama 10.

## Criterios de aceptación

- [x] Todas las tareas de `tasks.md` están tildadas (T-62 a T-74).
- [x] Pasa `cd backend && ./mvnw test`.
- [x] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [x] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [x] La rama entra a `developer` por pull request (C15).

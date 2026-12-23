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
- Llamada a `CalculadorGaps.calcular` (rama 06) para llevar gap, intervalo y doblados en la foto.

## No entra en esta rama

- Límite de pedidos REST y espectadores: rama 8.
- La pantalla: rama 9.

## Funcionalidades del MVP que cubre

- **RF-4:** Cabecera con pista, tipo de sesión y estado de la sala. El tiempo restante queda para V2.
- **RF-5:** Indicador de frescura: la página muestra el estado de la sala (activa, sin datos hace N s, finalizada) y reconecta sola. Un auto sin actualizar hace más de 1,5 s se marca como dato viejo.
- **RF-7:** Colores: violeta para la mejor vuelta global de la sala y verde para la mejor personal (la `ultima` de un piloto cuando coincide con su `mejor`). Además del color, la celda lleva un marcador, para no depender solo del color.
- **RF-8:** Con la sala inactiva, la página muestra “sala no activa, esperando datos”, reintenta sola y se llena cuando el piloto entra a una sesión.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-02 | Acks | Un componente aparte solo envía acks: el hilo escritor le pide uno después de aceptar un paquete. Un `sesion` se acepta cuando se aplica a una sala, nueva o existente, y un `timing` cuando actualiza al menos un auto. Todo lo demás se rechaza, no recibe ack y se cuenta: límite de salas, tipo no soportado, código duplicado, emisor duplicado, `sesion` obsoleto, `timing` de una clave desconocida y `timing` sin ningún auto aplicable. Un paquete rechazado no cambia la hora del último paquete, el emisor activo ni la IP de la sala. |
| RB-15 | Publicación | Foto inmutable `EstadoSala` por STOMP en `/topic/sala/{código}` y por REST en `GET /api/salas/{código}/estado`. El contrato está en «Contrato hacia el navegador». Un auto sin actualizar hace más de 1,5 s se marca como dato viejo. |
| RB-16 | Estados de la sala | `activa`: último paquete aceptado hace menos de 3 s. `sin_datos`: entre 3 s y 2 minutos sin paquetes (pausa, menú o app muda); la página muestra la última foto con el aviso. `finalizada`: entre 2 y 10 minutos sin paquetes; la última foto queda visible y marcada como finalizada, y es el resultado final que ve el ingeniero. Pasados 10 minutos la sala se borra. Cualquier paquete aceptado la devuelve a `activa` sin reiniciarla, salvo que cambien pista, layout, tipo o servidor. |
| RB-17 | Limpieza | Las salas se borran a los 10 minutos sin paquetes. El endpoint público limita a 60 pedidos por minuto por IP. |
| RB-21 | Sala inactiva | Un código sin sala responde “sala no activa, esperando datos”, no un error. |

### Contrato hacia el navegador

La página usa REST para la foto inicial y para reintentar mientras la sala no existe, y STOMP para las actualizaciones. Al reconectarse repite el pedido REST y vuelve a suscribirse. Con la sala inactiva reintenta cada 3 s, y de a 10 s después de un minuto.

- `GET /api/salas/{código}/estado` responde 200 con `{"estado":"inactiva"}` si no hay sala. Responde 400 si el código no tiene 16 caracteres hexadecimales y 429 si se supera el límite por IP.
- `EstadoSala` (REST y STOMP): `codigo`, `estado` (`activa`, `sin_datos`, `finalizada` o `inactiva`), `sinDatosMs`, `pista`, `layout`, `tipo` y `autos`.
- Cada auto: `i`, `posicion`, `piloto`, `auto`, `vueltas`, `ultima`, `mejor`, `gapLider`, `intervalo` (en ms, o `null`), `vueltasDoblado`, `estado` (`en_pista`, `boxes` o `desconectado`), `viejo`, `mejorGlobal` y `mejorPersonal`. Los tiempos van en ms y `null` es sin dato; la página los formatea.
- El nombre del piloto y del auto se muestran siempre como texto, nunca como HTML.
- `EstadoSala` no incluye la clave de la sala, el PIN ni la IP del emisor.

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-62 a T-74).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

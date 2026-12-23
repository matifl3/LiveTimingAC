# Spec: Frontend Angular de la sala

**Rama:** `feature/frontend-sala`  
**Depende de:** [07](../07-publicacion-rest-stomp/), [08](../08-limites-y-diagnostico/)  
**Tareas:** T-81 a T-98, con T-83b, T-89b, T-89c y T-98b  
**Cubre:** RF: RF-3, RF-4, RF-5, RF-6, RF-7, RF-8, RF-9 · otros: RC, RB-18 (mensaje «sala llena»), RNF-4, C13  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Una sola pantalla que muestra la sala en vivo, reconecta sola y comunica el estado de los datos.

## Entra en esta rama

- App Angular con `@stomp/stompjs` como única dependencia extra.
- `servicio-sala` con REST inicial, STOMP, reintentos y reconexión.
- Cabecera, tabla, marcas de color y mensajes de estado.
- Textos en un solo archivo, en español.
- Ruta `/s/{código}` y heartbeats STOMP de 10 s.
- Proxy de desarrollo (`proxy.conf.json` con `ws: true`). El backend se corre con `livetiming.origen-publico=http://localhost:4200`.
- Job de `ng test` en la CI.

## No entra en esta rama

- Entrada por la ruta principal, PIN y sala recordada: V2.
- Mapa, detalle por piloto y exportar: V2.

## Funcionalidades del MVP que cubre

- **RF-3:** Tabla de posiciones: posición, piloto, auto, vueltas, última y mejor vuelta, gap al líder, intervalo y estado (en pista, en boxes, desconectado). Los desconectados se muestran atenuados al final de la tabla.
- **RF-4:** Cabecera con pista, tipo de sesión y estado de la sala. El tiempo restante queda para V2.
- **RF-5:** Indicador de frescura: la página muestra el estado de la sala (activa, sin datos hace N s, finalizada) y reconecta sola. Un auto sin actualizar hace más de 1,5 s se marca como dato viejo.
- **RF-6:** Orden por posición en vivo en carrera y por mejor vuelta en práctica y qualy.
- **RF-7:** Colores: violeta para la mejor vuelta global de la sala y verde para la mejor personal (la `ultima` de un piloto cuando coincide con su `mejor`). Además del color, la celda lleva un marcador, para no depender solo del color.
- **RF-8:** Con la sala inactiva, la página muestra “sala no activa, esperando datos”, reintenta sola y se llena cuando el piloto entra a una sesión.
- **RF-9:** Formatos: tiempos `m:ss.mmm`, gaps con un decimal (`+1.2`), dato no disponible `—`. Interfaz en español, con diseño que se adapta al celular. Navegadores: las dos últimas versiones de Chrome, Edge, Firefox y Safari.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Contrato hacia el navegador

La página usa REST para la foto inicial y para reintentar mientras la sala no existe, y STOMP para las actualizaciones. Al reconectarse repite el pedido REST y vuelve a suscribirse. Con la sala inactiva reintenta cada 3 s, y de a 10 s después de un minuto. Cliente y servidor mandan heartbeats cada 10 s. Si la suscripción se rechaza con `sala_llena`, muestra “sala llena” sin tabla y vuelve a intentar cada 10 s. Con un 429 conserva lo que muestra y reintenta a su ritmo normal.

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

### Comportamiento de la página

- **Ruta.** La página de una sala es `/s/{código}`, con 16 caracteres `0-9a-f` en minúscula. Cualquier otra URL, incluida la raíz, y un 400 del REST muestran «link inválido», sin más pedidos.
- **Arranque.** Primero pide REST. Se suscribe por STOMP solo si la sala existe. Si pasa a `inactiva`, cierra la conexión (libera su lugar) y vuelve a consultar por REST.
- **Reintentos.** Con la sala inactiva o la conexión caída reintenta cada 3 s y, pasado un minuto, cada 10 s, sin rendirse. El minuto arranca al entrar en ese estado y se reinicia al salir.
- **Refresco.** Con la sala abierta, además de STOMP, pide REST cada 10 s, porque suscribirse no envía la foto. Descarta una respuesta REST si llegó un mensaje STOMP después de hacer el pedido.
- **Sin conexión.** Ante un corte, un error 5xx o falta de red muestra «sin conexión, reintentando». Si ya había tabla, la conserva atenuada.
- **429.** Conserva lo que muestra y reintenta a su ritmo normal. Si es la primera carga, muestra «cargando». Varias pestañas detrás de la misma IP comparten el cupo.
- **Heartbeats y segundo plano.** Los heartbeats de 10 s salen de un Web Worker, para que una pestaña oculta no los frene. Al volver a la pestaña, pide REST y reconecta si hace falta.
- **Sala llena.** Apaga la reconexión automática, muestra «sala llena» sin tabla y reintenta cada 10 s sin sacar el mensaje. El servidor no confirma la suscripción: se da por aceptada si llega una foto o pasan 2 s sin `ERROR`. Tras un corte, la propia página puede verlo hasta 40 s, y se acepta.

### Pantalla

- **Celular.** En menos de 600 px cada auto ocupa dos líneas, con todos los datos. A 360 px no hay scroll horizontal.
- **Navegadores.** Se prueban a mano Chrome, Edge y Firefox. Safari queda anotado como no verificado si no hay un equipo de Apple.
- **Marcas.** Violeta con `◆` y verde con `▲`, con contraste mínimo de 4,5:1.
- **Dato viejo.** En una sala `activa`, la fila `viejo` va en gris y cursiva. En `sin_datos` y `finalizada` no se marca fila por fila.
- **Textos.** Tipo: «Práctica», «Qualy», «Carrera» y `—` para -1. Autos: «En pista», «Boxes» y «Desconectado». `pista` `null` o vacía es `—`; un `layout` vacío se omite. Con la sala abierta y `autos` vacío: «sin pilotos todavía».
- **Sin datos.** «sin datos hace N s», con N en segundos enteros hacia abajo, siempre en segundos. `finalizada` no muestra N.
- **Formatos.** Gaps con un decimal y siempre en segundos (`+83.4`); 0 ms es `+0.0`. «+1 vuelta» o «+N vueltas» va en la columna Gap. El gap del líder es `—`. Los minutos de un tiempo crecen (`12:03.456`). `vueltas` `null` es `—`.
- **Nombres.** Los largos se cortan con `…`. El nombre del auto se muestra tal como llega.

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-81 a T-98, con T-83b, T-89b, T-89c y T-98b).
- [ ] Pasa `cd frontend && ng test --watch=false`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

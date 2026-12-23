# Spec: Frontend Angular de la sala

**Rama:** `feature/frontend-sala`  
**Depende de:** [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-81 a T-98  
**Cubre:** RF: RF-3, RF-4, RF-5, RF-6, RF-7, RF-8, RF-9 · otros: RC, RB-18 (mensaje «sala llena»), RNF-4, C13  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Una sola pantalla que muestra la sala en vivo, reconecta sola y comunica el estado de los datos.

## Entra en esta rama

- App Angular con `@stomp/stompjs` como única dependencia extra.
- `servicio-sala` con REST inicial, STOMP, reintentos y reconexión.
- Cabecera, tabla, marcas de color y mensajes de estado.
- Textos en un solo archivo, en español.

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

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-81 a T-98).
- [ ] Pasa `cd frontend && ng test --watch=false`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

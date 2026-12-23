# Plan: Frontend Angular de la sala

**Rama:** `feature/frontend-sala`  
**Depende de:** [07](../07-publicacion-rest-stomp/), [08](../08-limites-y-diagnostico/)  
**Tareas:** T-81 a T-98, con T-83b, T-89b, T-89c y T-98b  
**Cubre:** RF: RF-3, RF-4, RF-5, RF-6, RF-7, RF-8, RF-9 · otros: RC, RB-18 (mensaje «sala llena»), RNF-4, C13  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Módulo | Contenido | Cubre |
| --- | --- | --- |
| `servicio-sala` | Una sola clase con *signals* y RxJS: pide REST, se suscribe a STOMP si la sala existe, refresca por REST cada 10 s y, con la sala inactiva o sin conexión, reintenta cada 3 s y luego cada 10 s (después de un minuto). Ante un `ERROR` con `message` `sala_llena` muestra «sala llena» sin tabla y reintenta cada 10 s. Manda heartbeats cada 10 s desde un Web Worker. | RF-5, RF-8, RC, RB-18 |
| `pantalla-sala` | Cabecera (pista, layout, tipo, estado de la sala y «sin datos hace N s») y tabla. Los desconectados van atenuados al final. | RF-3, RF-4, RF-5, RF-6 |
| `formatos` | Funciones puras: tiempo `m:ss.mmm`, gap con un decimal, `—` para `null`, `+N vueltas`. | RF-9 |
| `marcas-vuelta` | Violeta (`mejorGlobal`) y verde (`mejorPersonal`) con un marcador además del color. | RF-7 |
| `textos` | Todos los textos de la interfaz en un solo archivo, en español. | RF-9, C13 |

## Modelo de datos

Las interfaces TypeScript `EstadoSala` y `AutoEstado` reproducen el contrato RC. Los tiempos llegan en milisegundos y `null` es «sin dato»; el formateo es solo de la pantalla.

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D14 | **Angular con *signals* y un solo servicio** de sala. | La pantalla tiene un solo flujo de datos. | NgRx. Dependencia fuera de lista y demasiado para esta pantalla. | RF-3, RF-5, C1 |
| D19 | **Refrescar por REST cada 10 s** con la sala abierta. | Suscribirse no envía la foto y `inactiva` se publica una sola vez: un cambio entre el REST y la suscripción se perdería. | Que el backend mande la foto al suscribirse: obliga a tocar el backend. | RF-5, RC |
| D20 | **Heartbeats desde un Web Worker**, con la opción que trae `@stomp/stompjs`. | El navegador frena los temporizadores de una pestaña oculta. | Los temporizadores de la página. | RB-18 |
| D15 | **Cliente `@stomp/stompjs`** para el navegador. | Es lo que la constitución lista y el backend ya habla STOMP. | SSE o WebSocket plano. Simplifican el cliente pero obligan a rehacer el contrato de la spec. | RC |

## Estrategia de tests

- `ng test --watch=false` con dobles de REST y STOMP y reloj simulado.
- Los textos y formatos son funciones puras fáciles de probar.

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RC | `codigoInvalidoDa400`, `estadoSalaNoIncluyeClaveNiPinNiIp`, `contratoDeEstadoSalaCoincideConLaSpec` |
| Ruta | `muestraLinkInvalidoSinPedidos` |
| Reintentos y reconexión | `reintentaCada3sYLuegoCada10s`, `reconectaTrasUnCorteConservandoLaTabla`, `refrescaPorRestCada10s`, `descartaRestMasViejoQueStomp`, `noSeSuscribeConLaSalaInactiva` |
| RB-18 (cliente) | `mandaHeartbeatsCada10s`, `muestraSalaLlenaYReintenta` |
| Formatos | `formateaTiempos`, `formateaGaps` |
| Marcas y filas | `marcaVioletaYVerdeConSimbolo`, `atenuaDesconectados`, `marcaDatoViejoSoloEnSalaActiva` |

### Verificación manual

- T-97: a 360 px de ancho se ven todos los datos y no hay scroll horizontal.
- T-98: con backend, `correr_app.py` y `ng serve` con proxy, DevTools cuenta unos 2 mensajes STOMP por segundo. Se prueba en Chrome y Edge; Firefox y Safari no se verifican.

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.

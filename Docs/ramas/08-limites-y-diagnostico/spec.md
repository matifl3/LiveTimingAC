# Spec: Límites, espectadores y diagnóstico

**Rama:** `feature/limites-y-diagnostico`  
**Depende de:** [02](../02-parser-paquetes/), [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-75 a T-80  
**Cubre:** RF: — · otros: RB-17 (límite REST), RB-18, RB-20, RNF-8, RNF-9  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Cerrar los límites de abuso del backend y el diagnóstico por contadores.

## Entra en esta rama

- Ventana de 1 minuto en `LimitadorVentana` (la rama 2 deja solo la de 1 s).
- Límite de 60 pedidos por minuto por IP en REST, con 429.
- IP del navegador detrás del proxy.
- Máximo de 3 espectadores STOMP por código, con heartbeats de 10 s.
- Un solo hilo para los mensajes que entran por el WebSocket.
- Resumen de contadores cada 60 s y un test por contador, incluidos `errores_escritor`, `limitados_rest`, `espectadores_rechazados` y `suscripciones_rechazadas`.

## No entra en esta rama

- Los límites por IP y por emisor de UDP: ya están en la rama 2.
- PIN y entrada por IP: V2.
- El borrado de salas a los 10 minutos (parte de RB-17): ya se hizo en la rama 7, con sus tests.
- Mostrar «sala llena» y reintentar en la página: rama 9.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-15 | Publicación (solo la entrada del WebSocket) | Los mensajes que entran por el WebSocket se procesan con un solo hilo, en el orden en que llegan: con varios, una desconexión puede adelantarse a su suscripción y dejarla registrada para siempre. |
| RB-17 | Limpieza | Las salas se borran a los 10 minutos sin paquetes. `GET /api/salas/{código}/estado` limita a 60 pedidos por minuto por IP, con una ventana fija por minuto de reloj (en el borde entre dos pueden pasar hasta el doble, y se acepta). Cuentan todos los pedidos a esa ruta, también los que responden 400 o `inactiva`; no cuentan otras rutas ni `/ws`. El pedido que sobra recibe 429 sin cuerpo ni `Retry-After` y se cuenta como `limitados_rest`. La página conserva lo que muestra y reintenta a su ritmo normal. Varias pestañas detrás de la misma IP comparten el cupo, y se acepta. |
| RB-18 | Espectadores | Hasta 3 conexiones STOMP simultáneas por código, incluida la del piloto si mira la página. Cuentan por código, exista o no la sala: el lugar se conserva aunque la sala se borre, se recree o se reinicie. Cada conexión tiene una sola suscripción a la vez; otra mientras está activa, repetida o a otro código, se rechaza. El lugar se libera al cancelar la suscripción o al cerrarse la conexión. Cliente y servidor mandan heartbeats cada 10 s, y una conexión muerta libera su lugar en 40 s como máximo. El conteo es atómico: nunca hay más de 3. Las consultas REST no cuentan. La cuarta recibe una trama `ERROR` con la cabecera `message` igual a `sala_llena`, se cierra esa conexión y se cuenta como `espectadores_rechazados`; la página muestra “sala llena” sin tabla y vuelve a intentar cada 10 s. Los envíos y suscripciones no permitidos se cuentan como `suscripciones_rechazadas`. No hay tope de conexiones WebSocket por IP: es un riesgo aceptado. |
| RB-20 | IP del navegador | Detrás de Caddy o nginx, en el mismo servidor, se toma de `X-Forwarded-For`, y solo si la conexión llega desde el proxy local (loopback, `127.0.0.0/8` o `::1`). Se usa el último valor del último encabezado, que es el que agrega el proxy; lo anterior lo puede inventar el cliente. Si falta, está vacío o no es una IP, se usa la dirección de la conexión. La IP se compara en su forma canónica. Que un cliente IPv6 rote direcciones para esquivar el límite es un riesgo aceptado. |

### Requisitos no funcionales

| ID | Tema | Requisito |
| --- | --- | --- |
| RNF-8 | Diagnóstico | Contadores en el log, con un resumen de nivel INFO cada 60 s: `recibidos`, `aceptados`, `invalidos`, `autos_descartados`, `sala_desconocida`, `sesion_obsoletos`, `timing_viejo`, `timing_cola`, `auto_sin_plantel`, `limitados_ip`, `limitados_emisor`, `salas_rechazadas`, `codigo_duplicado`, `emisor_duplicado`, `tipo_no_soportado`, `rondas_incompletas`, `errores_ack`, `errores_publicacion`, `errores_escritor` (un evento que falló en el hilo escritor), `limitados_rest`, `espectadores_rechazados`, `suscripciones_rechazadas` y, en V2, intentos de PIN fallidos. Los valores son acumulados desde el arranque. El primero sale a los 60 s y se imprime aunque no haya actividad. Lo escribe el `Tick`: una línea cuando pasaron 60 s o más desde la anterior, también si el reloj saltó varios minutos; si el hilo escritor se traba, no sale, y se acepta. Sin librerías de métricas. |
| RNF-9 | Seguridad | La clave viaja sin cifrar por UDP: quien capture el tráfico podría inyectar datos a esa sala. Quien tiene el link conoce los primeros 16 caracteres de la clave (64 de 128 bits). Ambos son riesgos aceptados por ahora. La sala finalizada conserva su código 10 minutos, lo que limita que otro lo ocupe. El endpoint público limita pedidos por IP y la clave completa nunca sale al navegador. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-75 a T-80).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

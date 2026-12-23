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
- Máximo de 3 espectadores STOMP por sala.
- Resumen de contadores cada 60 s y un test por contador.

## No entra en esta rama

- Los límites por IP y por emisor de UDP: ya están en la rama 2.
- PIN y entrada por IP: V2.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Reglas del backend de esta rama

| ID | Pieza | Regla |
| --- | --- | --- |
| RB-17 | Limpieza | Las salas se borran a los 10 minutos sin paquetes. El endpoint público limita a 60 pedidos por minuto por IP. |
| RB-18 | Espectadores | Hasta 3 conexiones STOMP simultáneas por sala, incluida la del piloto si mira la página. Las consultas REST no cuentan. Quien se conecta cuarto recibe un rechazo y la página muestra “sala llena”. |
| RB-20 | IP del navegador | Detrás de Caddy o nginx se toma de `X-Forwarded-For`, y solo si la conexión llega desde el proxy local. |

### Requisitos no funcionales

| ID | Tema | Requisito |
| --- | --- | --- |
| RNF-8 | Diagnóstico | Contadores en el log, con un resumen cada 60 s: recibidos, inválidos, sala desconocida, `sesion` obsoletos por `seq`, limitados por IP y por emisor, salas rechazadas por límite, códigos duplicados, emisores duplicados, tipos no soportados, rondas incompletas y, en V2, intentos de PIN fallidos. Sin librerías de métricas. Suma los de la rama 7: `errores_ack` y `errores_publicacion`. |
| RNF-9 | Seguridad | La clave viaja sin cifrar por UDP: quien capture el tráfico podría inyectar datos a esa sala. Quien tiene el link conoce los primeros 16 caracteres de la clave (64 de 128 bits). Ambos son riesgos aceptados por ahora. La sala finalizada conserva su código 10 minutos, lo que limita que otro lo ocupe. El endpoint público limita pedidos por IP y la clave completa nunca sale al navegador. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-75 a T-80).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

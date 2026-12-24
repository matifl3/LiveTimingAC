# Spec: Despliegue en el VPS

**Rama:** `feature/despliegue`  
**Depende de:** [08](../08-limites-y-diagnostico/), [09](../09-frontend-sala/), [10](../10-app-python-mejoras/) y las ramas de V2 (se hace al final; ver [Índice](../../task.md))  
**Tareas:** T-105 a T-112  
**Cubre:** RF: — · otros: RNF-1 a RNF-7, AP-4, C1 a C15  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Dejar el sistema funcionando en un VPS con HTTPS, UDP abierto y la app lista para entregar.

## Entra en esta rama

- Jar del backend y build del frontend.
- Caddy con estáticos, `/api` y `/ws` por `wss`.
- UDP 9600 abierto y backend como servicio.
- Zip de la app con `diagnostico=0` y host real, armado solo con archivos versionados (sin clave ni `link.txt`).
- Pruebas de carga y latencia manuales y revisión final contra la constitución.

## No entra en esta rama

- Nuevas funcionalidades.
- Alta disponibilidad o más de un servidor (C2).

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Requisitos no funcionales

| ID | Tema | Requisito |
| --- | --- | --- |
| RNF-1 | Latencia | Menos de 1 s de la pista al navegador: hasta 0,5 s de envío de la app, 0,25 s de publicación del backend y el resto de red. Lo verificable en el backend: la foto se publica a más tardar 250 ms después de aplicar un paquete. |
| RNF-2 | Carga | Unos 7 KB/s y 8 datagramas por segundo por sala de 20 autos; 100 salas son unos 800 datagramas por segundo, trivial para un solo hilo. Con uso gratuito y hasta 3 espectadores por sala, el tráfico hacia los navegadores es chico. |
| RNF-3 | Memoria | Hasta 64 autos por sala, 200 vueltas por auto y 100 mini-sectores con dos instantes por auto; con 200 salas es una carga chica. |
| RNF-4 | Robustez | Perder un paquete retrasa unos pocos autos por medio segundo y no bloquea al resto. Si el backend cae o se reinicia, las salas se pierden: la app pasa a “Sin conexión”, la sala se recrea con el siguiente `sesion` (máximo 5 s), los navegadores reconectan solos y el historial de vueltas y gaps empieza de cero. No se despliega durante una sesión en vivo. |
| RNF-5 | Red | VPS con IP pública y UDP 9600 abierto. Un PaaS que solo expone HTTP no sirve. |
| RNF-6 | HTTPS | Caddy o nginx delante, con `wss` para el WebSocket. El mismo dominio sirve el frontend compilado como archivos estáticos y reenvía `/api` y `/ws` al backend, así que no hay CORS. |
| RNF-7 | Versiones | Java 21, Spring Boot 4.x (la versión estable más nueva que ofrezca Spring Initializr), empaquetado como jar, y la versión LTS vigente de Angular. |
| RNF-8 | Diagnóstico | Contadores en el log, con un resumen de nivel INFO cada 60 s: `recibidos`, `aceptados`, `invalidos`, `autos_descartados`, `sala_desconocida`, `sesion_obsoletos`, `timing_viejo`, `timing_cola`, `auto_sin_plantel`, `limitados_ip`, `limitados_emisor`, `salas_rechazadas`, `codigo_duplicado`, `emisor_duplicado`, `tipo_no_soportado`, `rondas_incompletas`, `errores_ack`, `errores_publicacion`, `errores_escritor` (un evento que falló en el hilo escritor), `limitados_rest`, `espectadores_rechazados`, `suscripciones_rechazadas` y, en V2, intentos de PIN fallidos. Los valores son acumulados desde el arranque. El primero sale a los 60 s y se imprime aunque no haya actividad. Lo escribe el `Tick`: una línea cuando pasaron 60 s o más desde la anterior, también si el reloj saltó varios minutos; si el hilo escritor se traba, no sale, y se acepta. Sin librerías de métricas. |
| RNF-9 | Seguridad | La clave viaja sin cifrar por UDP: quien capture el tráfico podría inyectar datos a esa sala. Quien tiene el link conoce los primeros 16 caracteres de la clave (64 de 128 bits). Ambos son riesgos aceptados por ahora. La sala finalizada conserva su código 10 minutos, lo que limita que otro lo ocupe. El endpoint público limita pedidos por IP y la clave completa nunca sale al navegador. |

### Mejora de la app que se cierra aquí

- **AP-4:** Entregar con `diagnostico=0` y el host real.

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-105 a T-112).
- [ ] Pasa `cd backend && ./mvnw test && cd ../frontend && ng test --watch=false && cd ../AppPython && python tests/check_py33.py`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

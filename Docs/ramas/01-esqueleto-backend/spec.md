# Spec: Esqueleto del backend y tests de constitución

**Rama:** `feature/esqueleto-backend`  
**Depende de:** ninguna  
**Tareas:** T-01 a T-08  
**Cubre:** RF: — · otros: C1, C2, C4, C5, C11, RNF-7  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Dejar el proyecto Maven listo, con el reloj inyectable y los tests que vigilan la constitución, antes de escribir ninguna regla de negocio.

## Entra en esta rama

- Proyecto generado con Spring Initializr dentro de `backend/`.
- Bean `Clock` y el `RelojFalso` de pruebas.
- Cuatro tests que vigilan los principios C1, C4, C5 y C11.

## No entra en esta rama

- Cualquier lógica de salas, paquetes o publicación.
- El frontend y la app de Python.

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Principios de la constitución que esta rama hace cumplir

1. **Stack cerrado.** Backend: Java 21 y Spring Boot (web, websocket, validation, test).
   Frontend: Angular, RxJS y un cliente STOMP. App del juego: Python 3.3 con solo la
   librería estándar. Nada más sin aprobación.
   *Se verifica:* `pom.xml` y `package.json` solo tienen las dependencias de esta lista.

2. **Un backend, un frontend, un servidor.** Un solo módulo Maven, una sola app Angular y
   el despliegue en un único VPS. Sin microservicios, colas ni caches externas.
   *Se verifica:* hay un único `pom.xml` y no tiene `<modules>`.

4. **Todo en memoria.** No hay base de datos, ORM, Redis ni archivos de estado. Si se
   reinicia el backend, se pierden las salas, y eso es lo esperado. El navegador solo
   guarda la última sala en `localStorage`.
   *Se verifica:* buscar `@Entity`, `jakarta.persistence`, `spring-boot-starter-data` y
   `JdbcTemplate` devuelve 0 resultados.

5. **Un solo escritor.** Solo el hilo procesador modifica las salas. Los demás leen la
   foto `EstadoSala`, que es inmutable (records y `List.copyOf`). No se usan locks. Los
   índices y los contadores de límites (por IP, por emisor, espectadores) son mapas
   concurrentes y estructuras atómicas del JDK; los índices los escribe solo el hilo
   escritor.
   *Se verifica:* `EstadoSala` y sus tipos internos son `record`. Buscar `synchronized`
   y `Lock` en el paquete de salas devuelve 0 resultados, y ninguna sala se modifica
   fuera del hilo escritor.

11. **Tests deterministas.** No dependen de la red real, de la hora real ni de `sleep`.
    El tiempo se inyecta con `Clock`.
    *Se verifica:* buscar `Thread.sleep` y `Instant.now()` en `src/test` devuelve 0
    resultados, y en `src/main` solo aparece `Clock`.

### Requisito de versiones

| ID | Tema | Requisito |
| --- | --- | --- |
| RNF-7 | Versiones | Java 21, Spring Boot 4.x (la versión estable más nueva que ofrezca Spring Initializr), empaquetado como jar, y la versión LTS vigente de Angular. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-01 a T-08).
- [ ] Pasa `cd backend && ./mvnw test`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).

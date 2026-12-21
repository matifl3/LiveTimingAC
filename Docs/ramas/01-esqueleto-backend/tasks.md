# Tareas: Esqueleto del backend y tests de constitución

**Rama:** `feature/esqueleto-backend`  
**Depende de:** ninguna  
**Tareas:** T-01 a T-08  
**Cubre:** RF: — · otros: C1, C2, C4, C5, C11, RNF-7  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [x] **T-01** Generar el proyecto en Spring Initializr dentro de `backend/`: Maven, Java 21, Spring Boot 4.x (la más nueva), jar, paquete `ac.livetiming`, dependencias Spring Web, WebSocket y Validation.
  *Cubre:* RNF-7, C1, C2. *Hecho cuando:* `./mvnw test` pasa con el test de contexto, y `pom.xml` no tiene `<modules>` ni otras dependencias que las tres más los starters de test de esos módulos.
- [x] **T-02** Ignorar `backend/target/` y archivos del IDE en `.gitignore`.
  *Cubre:* C2. *Hecho cuando:* tras compilar, `git status` no lista `target/`.
- [x] **T-03** Crear `ConfiguracionReloj` que expone el `Clock` del sistema como bean.
  *Cubre:* C11, RB-16. *Hecho cuando:* un test inyecta el `Clock` y lo obtiene.
- [x] **T-04** Crear en `src/test` el `RelojFalso`, un `Clock` que se adelanta a mano con `avanzar(Duration)`.
  *Cubre:* C11. *Hecho cuando:* un test lo adelanta 3 s y el instante leído avanzó exactamente 3 s.
- [x] **T-05** Test de constitución C4: ningún archivo de `src` contiene `@Entity`, `jakarta.persistence`, `spring-boot-starter-data` ni `JdbcTemplate`.
  *Cubre:* C4. *Hecho cuando:* pasa, y falla al agregar temporalmente `import jakarta.persistence.Entity` en un archivo (se revierte).
- [x] **T-06** Test de constitución C5: el paquete `salas` no contiene `synchronized` ni `Lock`.
  *Cubre:* C5. *Hecho cuando:* pasa, y falla al agregar temporalmente un `synchronized` en una clase de `salas`.
- [x] **T-07** Test de constitución C11: `src/test` no contiene `Thread.sleep` ni `Instant.now()`, y `src/main` no contiene `Instant.now()`.
  *Cubre:* C11. *Hecho cuando:* pasa, y falla al agregar temporalmente `Thread.sleep(1)` en un test.
- [x] **T-08** Test de constitución C1: las dependencias del `pom.xml` son solo las permitidas: `spring-boot-starter-webmvc`, `-websocket` y `-validation`, y sus starters de test (`-webmvc-test`, `-websocket-test`, `-validation-test`).
  *Cubre:* C1. *Hecho cuando:* pasa, y falla al agregar temporalmente `spring-boot-starter-actuator`.

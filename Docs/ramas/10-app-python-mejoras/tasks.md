# Tareas: Mejoras de la app de Python

**Rama:** `feature/app-python-mejoras`  
**Depende de:** [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-99 a T-104  
**Cubre:** RF: RF-2 · otros: AP-1, AP-2, AP-3, AP-5, C6, C14  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [ ] **T-99** AP-5: código del link de 16 caracteres.
  *Cubre:* RF-2, AP-5. *Hecho cuando:* `python tests/check_py33.py` sale con 0, y con `correr_app.py` el link de la ventana y de `link.txt` tiene 16 caracteres después de `link_base`.
- [ ] **T-100** AP-2: guardar la clave en un archivo aparte de `config.ini` e ignorarlo en git.
  *Cubre:* RF-2, AP-2. *Hecho cuando:* tras pisar `config.ini` con una copia con `sala=` vacío, la app conserva la misma clave y el mismo link, y el archivo nuevo no aparece en `git status`.
- [ ] **T-101** AP-3: descartar acks que no vengan del host y puerto configurados, que no sean JSON con `t` igual a `ack` o cuyo `seq` no se haya enviado.
  *Cubre:* AP-3. *Hecho cuando:* con el listener enviando un ack falso desde otro puerto, el contador de acks de la ventana no sube; con uno válido, sí.
- [ ] **T-102** AP-1: reintentar abrir el socket dentro del tick, con un intervalo, sin hilos nuevos.
  *Cubre:* AP-1, C14. *Hecho cuando:* con un `host` inexistente la app arranca sin error y, al corregir la red y esperar el intervalo, pasa a enviar y la ventana muestra la causa mientras tanto.
- [ ] **T-103** Actualizar el `README.md` de la app: link de 16 caracteres, clave en archivo aparte y acks validados. El protocolo no cambia.
  *Cubre:* C6. *Hecho cuando:* el README ya no menciona 8 caracteres ni la clave en `config.ini`.
- [ ] **T-104** Prueba en el juego real de AP-1 a AP-5.
  *Cubre:* AP-1 a AP-5. *Hecho cuando:* en AC la ventana dice Conectado contra el backend, el link tiene 16 caracteres y el log no muestra excepciones.

### Pendiente de aprobación (no bloquea nada)

- [ ] **T-113** Hacer que `tests/listener.py` devuelva código de salida distinto de 0 si recibió paquetes inválidos, para poder automatizar C12 en Python. Es un cambio en los tests, no en la app.
  *Cubre:* C12, C14. *Hecho cuando:* `python tests/listener.py` termina con 0 con la app normal y con 1 si se le envía un datagrama inválido a mano.

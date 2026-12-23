# Tareas: Mejoras de la app de Python

**Rama:** `feature/app-python-mejoras`  
**Depende de:** [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-99 a T-104, con T-99b y T-103b  
**Cubre:** RF: RF-2 · otros: AP-1, AP-2, AP-3, AP-5, AP-6, C6, C9, C14  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [x] **T-99** AP-5: código del link de 16 caracteres, en su propia línea de una ventana más ancha, y `link_base` vacío o sin `/` final. Primer test con `unittest`.
  *Cubre:* RF-2, AP-5. *Hecho cuando:* pasan los tests de AP-5, y con `correr_app.py` y un `link_base` de 40 caracteres el link de la ventana y de `link.txt` está completo.
- [x] **T-99b** AP-6: validar la clave al arrancar.
  *Cubre:* AP-6. *Hecho cuando:* pasan los tests de AP-6 y el log avisa cuando se regenera.
- [x] **T-100** AP-2: clave en `%APPDATA%\LiveTiming\sala.txt`, migración desde `config.ini` y aviso «link temporal». `correr_app.py` usa un archivo temporal salvo que se le pida otro.
  *Cubre:* RF-2, AP-2. *Hecho cuando:* pasan los tests de AP-2 y, tras correr `correr_app.py`, ni `config.ini` ni el `%APPDATA%` real cambiaron.
- [ ] **T-101** AP-3: validar los acks y contar los descartados.
  *Cubre:* AP-3. *Hecho cuando:* pasan los tests de AP-3 y, contra `listener.py`, la app sigue mostrando Conectado.
- [ ] **T-102** AP-1: reintentar abrir el socket dentro del tick, con tope y causa en la ventana.
  *Cubre:* AP-1, C14. *Hecho cuando:* pasan los tests de AP-1: con un resolutor falso que falla y después responde, la app reintenta en los tiempos fijados y pasa a enviar.
- [ ] **T-103** Actualizar el `README.md` de la app y los comentarios de `config.ini`, y sumar `link.txt` a `.gitignore`. El protocolo no cambia.
  *Cubre:* C6. *Hecho cuando:* describen el reintento, la validación de acks, `sala.txt`, el link de 16 y la reinstalación; no queda «8 caracteres», `sala=` sale de `config.ini` y `link.txt` no aparece en `git status`.
- [ ] **T-103b** Correr los tests de la app en la CI (job `app-python`) y sumar el comando a `CLAUDE.md`.
  *Cubre:* C12. *Hecho cuando:* el job pasa en el pull request y falla si se rompe un test.
- [ ] **T-104** Prueba en el juego real de AP-1, AP-2, AP-3, AP-5 y AP-6, según «Verificación manual» del plan.
  *Cubre:* AP-1 a AP-3, AP-5, AP-6. *Hecho cuando:* el link de 16 caracteres abre la sala, la app vuelve a Conectado al prender el backend, reinstalar conserva el link y `py_log.txt` no muestra excepciones.

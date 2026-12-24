# Tareas: Despliegue en el VPS

**Rama:** `feature/despliegue`  
**Depende de:** [08](../08-limites-y-diagnostico/), [09](../09-frontend-sala/), [10](../10-app-python-mejoras/) y las ramas de V2 (se hace al final; ver [Índice](../../task.md))  
**Tareas:** T-105 a T-112  
**Cubre:** RF: — · otros: RNF-1 a RNF-7, AP-4, C1 a C15  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [ ] **T-105** Generar el jar del backend.
  *Cubre:* RNF-7. *Hecho cuando:* `./mvnw package` termina en verde y `java -jar` arranca con HTTP y UDP 9600.
- [ ] **T-106** Compilar el frontend.
  *Cubre:* RNF-6. *Hecho cuando:* `ng build` genera la carpeta de salida sin errores.
- [ ] **T-107** Escribir el `Caddyfile`: estáticos, `/api` y `/ws` al backend, con `wss`. El backend se levanta con `livetiming.origen-publico=https://<dominio>`; sin eso `/ws` responde 403 detrás del proxy.
  *Cubre:* RNF-6, D16. *Hecho cuando:* `curl https://<dominio>/api/salas/<código>/estado` responde 200 y el navegador conecta por `wss`.
- [ ] **T-108** Abrir UDP 9600 en el VPS y dejar el backend como servicio que arranca solo.
  *Cubre:* RNF-5, RNF-4. *Hecho cuando:* `python tests/correr_app.py --host <vps>` muestra Conectado (el ack sale de la misma IP a la que la app envía, AP-3), y tras reiniciar el VPS el backend vuelve solo.
- [ ] **T-109** Armar el zip de la app para entrega desde los archivos versionados (`git archive`), con `diagnostico=0` y el host real.
  *Cubre:* AP-4. *Hecho cuando:* el `config.ini` del zip tiene esos dos valores, no trae `sala` y el zip no incluye `link.txt`.
- [ ] **T-110** Prueba de carga manual con 100 salas.
  *Cubre:* RNF-2. *Hecho cuando:* con 100 instancias de `correr_app.py` y claves distintas durante 5 minutos, el log no muestra descartes de la cola y la tabla de una sala sigue fluida.
- [ ] **T-111** Medir la latencia de punta a punta.
  *Cubre:* RNF-1. *Hecho cuando:* se anota la diferencia entre un cambio en el simulador y su aparición en pantalla, en 10 mediciones, y el valor típico es menor que 1 s.
- [ ] **T-112** Revisión final contra la constitución.
  *Cubre:* C1 a C15. *Hecho cuando:* los tests de constitución, `./mvnw test`, `ng test --watch=false` y `check_py33.py` pasan, y `main` tiene protección de rama que exige PR.
